package cc.openxiot.product.api.product.firmware;

import cc.openxiot.common.person.Person;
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
import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobServiceClient;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.bson.types.ObjectId;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@ApplicationScoped
public class ProductFirmwareUploadTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String TOKEN_PREFIX = "fwup_";

    @Inject
    ProductRepository repository;

    @Inject
    ProductFirmwareService firmwareService;

    @Inject
    BlobServiceClient blob;

    @ConfigProperty(name = "azure.storage.account.name")
    String accountName;

    @ConfigProperty(name = "azure.storage.files.container.name")
    String containerName;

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
     * 401 Token 无效/过期，400 缺参，404 固件组不存在，409 versionName 重复，500 Azure 上传失败。
     */
    public UploadResult upload(String tokenValue, String originalFilename, InputStream inputStream,
                               String versionName, String memo, int minUpgradeVersionCode) throws FirmwareUploadException {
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

        // ③ 同固件组下 versionName 不允许重复（写 Azure 之前判，避免孤儿 blob）
        if (findInstanceByName(firmware, versionName) != null) {
            throw new FirmwareUploadException(409, "product firmware instance already exist");
        }

        // ④ 落 Azure（边读边算 size 与 md5）
        String organizationId = product.basic.organization;
        String safeFileName = sanitizeFilename(originalFilename);
        String blobPath = String.format("%s/product/firmware/%s", organizationId, safeFileName);
        Uploaded uploaded = uploadToAzure(blobPath, inputStream);

        String url = String.format("https://%s.blob.core.windows.net/%s/%s/product/firmware/%s",
                accountName, containerName, organizationId, safeFileName);

        // ⑤ 实例：development / simple / code 由服务端顺延 / creator 取 Token 创建人
        Creator creator = toCreator(token.creator);
        ProductFirmwareInstance instance = new ProductFirmwareInstance()
                .lifecycle(Lifecycle.DEVELOPMENT)
                .version(new GenericVersion().name(versionName).code(0))
                .minUpgradeVersionCode(minUpgradeVersionCode)
                .type(ProductFirmware.Type.SIMPLE)
                .simple(new ProductFirmwareInstance.FirmwareSimple()
                        .memo(memo)
                        .url(url)
                        .size(uploaded.size())
                        .md5(uploaded.md5()))
                .creator(creator)
                .updater(new Updater().id(creator.id()).name(creator.name()).timestamp(creator.timestamp()));

        // ⑥ 实例与 Token lastUsedTime 合并为一次 repository.update
        firmwareService.addInstance(product, token.firmwareName, instance);
        token.lastUsedTime = new Date();
        repository.update(product);

        return new UploadResult(organizationId, creator.id(), instance);
    }

    // 从 part 输入流落到 Azure Blob，同时算 size 与 md5；测试里可覆写此方法绕开真实 Azure
    protected Uploaded uploadToAzure(String blobPath, InputStream inputStream) throws FirmwareUploadException {
        Path temp = null;
        try {
            temp = Files.createTempFile("firmware-", ".bin");
            MessageDigest digest = MessageDigest.getInstance("MD5");
            try (InputStream in = inputStream;
                 DigestInputStream digestIn = new DigestInputStream(in, digest);
                 OutputStream out = Files.newOutputStream(temp)) {
                digestIn.transferTo(out);
            }

            long size = Files.size(temp);
            String md5 = HexFormat.of().formatHex(digest.digest());

            BlobClient blobClient = blob.getBlobContainerClient(containerName).getBlobClient(blobPath);
            blobClient.uploadFromFile(temp.toString(), true);

            return new Uploaded(size, md5);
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

    public record UploadResult(String organizationId, String creatorId, ProductFirmwareInstance instance) {
    }

    record Uploaded(long size, String md5) {
    }

    // ------------------------------------------------------------------

    private static String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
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

    // 与 service-storage StorageResource.sanitizeFilename 一致：UUID + 原扩展名
    static String sanitizeFilename(String fileName) {
        String name = UUID.randomUUID().toString().toLowerCase();
        int dotIndex = fileName.lastIndexOf('.');
        // 点不能在开头（隐藏文件）或结尾（无有效扩展名）
        if (dotIndex > 0 && dotIndex < fileName.length() - 1) {
            String extension = fileName.substring(dotIndex + 1).toLowerCase();
            return name + "." + extension;
        }
        return name;
    }
}
