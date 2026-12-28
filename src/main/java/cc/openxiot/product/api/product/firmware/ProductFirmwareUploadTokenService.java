package cc.openxiot.product.api.product.firmware;

import cc.openxiot.common.person.Person;
import cc.openxiot.common.role.OxRole;
import cc.openxiot.product.db.product.ProductEntity;
import cc.openxiot.product.db.product.ProductRepository;
import cc.openxiot.product.db.product.firmware.ProductFirmwareEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareInstanceEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareUploadTokenEntity;
import cn.geekcity.xiot.spec.by.Creator;
import cn.geekcity.xiot.spec.by.Updater;
import cn.geekcity.xiot.spec.lifecycle.Lifecycle;
import cn.geekcity.xiot.spec.product.firmware.ProductFirmware;
import cn.geekcity.xiot.spec.product.firmware.ProductFirmwareInstance;
import cn.geekcity.xiot.spec.version.GenericVersion;
import io.smallrye.jwt.build.Jwt;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.bson.types.ObjectId;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.jwt.Claims;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

@ApplicationScoped
public class ProductFirmwareUploadTokenService {

    private static final String TOKEN_PREFIX = "fwup_";
    // 与前端手动上传固件一致：classify=product, type=firmware
    private static final String STORAGE_CLASSIFY = "product";
    private static final String STORAGE_TYPE = "firmware";
    // 调 service-storage 时自签 JWT 的 upn
    private static final String SERVICE_UPN = "service-product";
    private static final long SERVICE_TOKEN_EXPIRES_SECONDS = 300;

    @Inject
    ProductRepository repository;

    @Inject
    ProductFirmwareService firmwareService;

    @Inject
    @RestClient
    StorageClient storageClient;

    @ConfigProperty(name = "mp.jwt.verify.issuer")
    String issuer;

    // ------------------------------------------------------------------
    // Token CRUD
    // ------------------------------------------------------------------

    public ProductFirmwareUploadTokenEntity create(String productId, String name, String firmwareName, Date expireTime, Person creator) {
        ProductEntity product = firmwareService.findProduct(productId);

        requireText(name, "name");
        requireText(firmwareName, "firmwareName");

        // Token 必须绑定到已存在的固件组
        if (product.findFirmware(firmwareName) == null) {
            throw new IllegalArgumentException("product firmware not found");
        }

        checkExpireTime(expireTime);

        if (product.firmwareUploadTokens == null) {
            product.firmwareUploadTokens = new ArrayList<>();
        }

        ProductFirmwareUploadTokenEntity entity = new ProductFirmwareUploadTokenEntity();
        entity.id = new ObjectId().toHexString();
        entity.name = name;
        entity.firmwareName = firmwareName;
        entity.token = generateToken();
        entity.creator = creator;
        entity.createTime = new Date();
        entity.expireTime = expireTime;

        product.firmwareUploadTokens.add(entity);
        repository.update(product);

        return entity;
    }

    public ProductFirmwareUploadTokenEntity update(String productId, String id, String name, Date expireTime) {
        ProductEntity product = firmwareService.findProduct(productId);

        requireText(id, "id");
        requireText(name, "name");
        checkExpireTime(expireTime);

        ProductFirmwareUploadTokenEntity entity = product.findFirmwareUploadToken(id);
        if (entity == null) {
            throw new IllegalArgumentException("product firmware upload token not found");
        }

        // 只允许改备注名与过期时间；firmwareName 与 token 值不可改（换固件组 = 删除重建）
        entity.name = name;
        entity.expireTime = expireTime;
        repository.update(product);

        return entity;
    }

    public void delete(String productId, String id) {
        ProductEntity product = firmwareService.findProduct(productId);

        requireText(id, "id");
        product.deleteFirmwareUploadToken(id);
        repository.update(product);
    }

    public List<ProductFirmwareUploadTokenEntity> list(String productId) {
        ProductEntity product = firmwareService.findProduct(productId);

        if (product.firmwareUploadTokens == null) {
            return new ArrayList<>();
        }

        return product.firmwareUploadTokens;
    }

    public ProductEntity findProduct(String productId) {
        return firmwareService.findProduct(productId);
    }

    // ------------------------------------------------------------------
    // Token 上传（CI 调用，无 JWT）
    // ------------------------------------------------------------------

    /**
     * 上传固件并创建实例。错误场景抛 {@link FirmwareUploadException}，携带 HTTP 状态码：
     * 401 Token 无效/过期，400 缺参，404 固件组不存在，409 versionName 重复，500 存储上传失败。
     */
    public UploadResult upload(String tokenValue, String originalFilename, InputStream inputStream,
                               String versionName, String memo, int minUpgradeVersionCode) throws FirmwareUploadException {
        return upload(tokenValue, originalFilename, inputStream, versionName, memo, null, minUpgradeVersionCode);
    }

    public UploadResult upload(String tokenValue, String originalFilename, InputStream inputStream,
                               String versionName, String memo, String releaseNote, int minUpgradeVersionCode) throws FirmwareUploadException {
        // ① Token 校验：不存在 / 已过期均 401
        if (tokenValue == null || tokenValue.isBlank()) {
            throw new FirmwareUploadException(401, "upload token is empty");
        }

        ProductEntity product = repository.findByUploadToken(tokenValue);
        if (product == null) {
            throw new FirmwareUploadException(401, "upload token is invalid");
        }

        ProductFirmwareUploadTokenEntity token = product.findFirmwareUploadTokenByToken(tokenValue);
        if (token == null || token.isExpired(new Date())) {
            throw new FirmwareUploadException(401, "upload token is expired");
        }

        // ② 绑定的固件组仍存在 + 入参校验
        ProductFirmwareEntity firmware = product.findFirmware(token.firmwareName);
        if (firmware == null) {
            throw new FirmwareUploadException(404, "product firmware not found");
        }

        if (inputStream == null || originalFilename == null || originalFilename.isBlank()) {
            throw new FirmwareUploadException(400, "file is empty");
        }

        if (versionName == null || versionName.isBlank()) {
            throw new FirmwareUploadException(400, "versionName is empty");
        }

        // ③ 同固件组下 versionName 不允许重复（上传到存储之前判，避免孤儿 blob）
        if (findInstanceByName(firmware, versionName) != null) {
            throw new FirmwareUploadException(409, "product firmware instance already exist");
        }

        // ④ 走 service-storage 上传（与前端手动上传同一路径，边读边算 size、md5 与 sha256）
        String organizationId = product.basic.organization;
        Uploaded uploaded = uploadToStorage(organizationId, originalFilename, inputStream);

        // ⑤ 实例：development / simple / code 由服务端顺延 / creator 取 Token 创建人
        Creator creator = toCreator(token.creator);
        ProductFirmwareInstance instance = new ProductFirmwareInstance()
                .lifecycle(Lifecycle.DEVELOPMENT)
                .version(new GenericVersion().name(versionName).code(0))
                .minUpgradeVersionCode(minUpgradeVersionCode)
                .type(ProductFirmware.Type.SIMPLE)
                .simple(new ProductFirmwareInstance.FirmwareSimple()
                        .memo(memo)
                        .url(uploaded.url())
                        .size(uploaded.size())
                        .md5(uploaded.md5()))
                .creator(creator)
                .updater(new Updater().id(creator.id()).name(creator.name()).timestamp(creator.timestamp()));

        // ⑥ 实例与 Token lastUsedTime 合并为一次 repository.update
        firmwareService.addInstance(product, token.firmwareName, instance, uploaded.sha256(), releaseNote);
        token.lastUsedTime = new Date();
        repository.update(product);

        return new UploadResult(organizationId, creator.id(), instance, uploaded.sha256(), releaseNote);
    }

    // 先把 part 落临时文件同时算 size/md5/sha256，再经 service-storage 换 SAS 上传地址并 PUT；
    // 测试里可覆写此方法绕开真实存储
    protected Uploaded uploadToStorage(String organizationId, String originalFilename, InputStream inputStream) throws FirmwareUploadException {
        Path temp = null;
        try {
            temp = Files.createTempFile("firmware-", ".bin");
            MessageDigest md5Digest = MessageDigest.getInstance("MD5");
            MessageDigest sha256Digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = inputStream;
                 DigestInputStream md5In = new DigestInputStream(in, md5Digest);
                 DigestInputStream sha256In = new DigestInputStream(md5In, sha256Digest);
                 OutputStream out = Files.newOutputStream(temp)) {
                sha256In.transferTo(out);
            }

            long size = Files.size(temp);
            String md5 = HexFormat.of().formatHex(md5Digest.digest());
            String sha256 = HexFormat.of().formatHex(sha256Digest.digest());

            StorageUploadResponse.Data uploadUrl = requestUploadUrl(organizationId, originalFilename);
            putToStorage(uploadUrl.upload, temp);

            return new Uploaded(uploadUrl.download, size, md5, sha256);
        } catch (FirmwareUploadException e) {
            throw e;
        } catch (Exception e) {
            throw new FirmwareUploadException(500, "upload firmware to storage failed: " + e.getMessage(), e);
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                }
            }
        }
    }

    // 向 service-storage 申请上传地址（service-storage 有 @RolesAllowed，服务间用自签 developer JWT）
    protected StorageUploadResponse.Data requestUploadUrl(String organizationId, String originalFilename) throws FirmwareUploadException {
        StorageUploadResponse response;
        try {
            String authorization = "Bearer " + serviceToken();
            response = storageClient.getUploadUrl(authorization, organizationId, STORAGE_CLASSIFY, STORAGE_TYPE, originalFilename);
        } catch (Exception e) {
            throw new FirmwareUploadException(500, "upload firmware to storage failed: " + e.getMessage(), e);
        }

        if (response == null || !response.success || response.data == null
                || isBlank(response.data.upload) || isBlank(response.data.download)) {
            String message = response != null && response.message != null ? response.message : "invalid response";
            throw new FirmwareUploadException(500, "upload firmware to storage failed: " + message);
        }

        return response.data;
    }

    // 与前端手动上传一致：PUT 到 SAS 地址（写权限、15 分钟过期），BlockBlob + application/octet-stream。
    // 必须带 Content-Length：Azure Blob Put Blob 不接受 Transfer-Encoding: chunked。
    // 不要改回 JAX-RS Client + Entity.entity(File)：请求体超过 1 MB 时 RESTEasy 会落临时文件，
    // DELETE_ON_CLOSE 导致拿不到文件长度，最终发出 chunked PUT 被 Azure 以 HTTP 400 拒绝。
    protected void putToStorage(String uploadUrl, Path file) throws FirmwareUploadException {
        try (HttpClient client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(10))
                .build()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(uploadUrl))
                    .timeout(Duration.ofMinutes(5))
                    .header("x-ms-blob-type", "BlockBlob")
                    .header("Content-Type", "application/octet-stream")
                    .PUT(HttpRequest.BodyPublishers.ofFile(file))
                    .build();
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            int status = response.statusCode();
            if (status != 200 && status != 201 && status != 204) {
                throw new FirmwareUploadException(500, "upload firmware to storage failed: HTTP " + status);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FirmwareUploadException(500, "upload firmware to storage failed: " + e.getMessage(), e);
        } catch (IOException e) {
            throw new FirmwareUploadException(500, "upload firmware to storage failed: " + e.getMessage(), e);
        }
    }

    // 服务间 JWT：与 service-storage 共用同一把签名/验签密钥，issuer 与其 mp.jwt.verify.issuer 一致
    protected String serviceToken() {
        long expirationTimestamp = System.currentTimeMillis() / 1000 + SERVICE_TOKEN_EXPIRES_SECONDS;
        return Jwt.issuer(issuer)
                .upn(SERVICE_UPN)
                .claim("username", SERVICE_UPN)
                .groups(new HashSet<>(List.of(OxRole.DEVELOPER)))
                .claim(Claims.birthdate.name(), new Date().toString())
                .expiresAt(expirationTimestamp)
                .sign();
    }

    public record UploadResult(String organizationId, String creatorId, ProductFirmwareInstance instance, String sha256, String releaseNote) {
    }

    record Uploaded(String url, long size, String md5, String sha256) {
    }

    // ------------------------------------------------------------------

    // 不能把 SecureRandom 放静态字段：native image 构建期会判定为 image heap 中的随机数实例而失败
    private static String generateToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return TOKEN_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is empty");
        }
    }

    // expireTime 可空（永不过期）；非空时必须晚于当前时间
    private static void checkExpireTime(Date expireTime) {
        if (expireTime != null && !expireTime.after(new Date())) {
            throw new IllegalArgumentException("expireTime must be in the future");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static ProductFirmwareInstanceEntity findInstanceByName(ProductFirmwareEntity firmware, String versionName) {
        if (firmware.instances == null) {
            return null;
        }

        for (ProductFirmwareInstanceEntity instance : firmware.instances) {
            if (instance.version != null && Objects.equals(instance.version.name, versionName)) {
                return instance;
            }
        }

        return null;
    }

    private static Creator toCreator(Person person) {
        long timestamp = person.timestamp != null ? person.timestamp.getTime() : System.currentTimeMillis();
        return new Creator().id(person.id).name(person.name).timestamp(timestamp);
    }
}
