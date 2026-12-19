package cc.openxiot.product.api.product.firmware;

import cc.openxiot.common.person.Person;
import cc.openxiot.product.db.product.ProductEntity;
import cc.openxiot.product.db.product.ProductRepository;
import cc.openxiot.product.db.product.basic.ProductBasicEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareUploadTokenEntity;
import cn.geekcity.xiot.spec.product.firmware.ProductFirmware;
import cn.geekcity.xiot.spec.product.firmware.ProductFirmwareInstance;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProductFirmwareUploadTokenServiceTest {

    private static final String MD5 = "d41d8cd98f00b204e9800998ecf8427e";

    private FakeProductRepository repository;
    private FakeUploadTokenService service;
    private ProductFirmwareService firmwareService;
    private ProductEntity product;

    @BeforeEach
    void setUp() {
        product = productWithFirmware("main");
        repository = new FakeProductRepository(product);

        firmwareService = new ProductFirmwareService();
        firmwareService.repository = repository;

        service = new FakeUploadTokenService();
        service.repository = repository;
        service.firmwareService = firmwareService;
        service.accountName = "test-account";
        service.containerName = "test-container";
    }

    // ------------------------------------------------------------------
    // CRUD
    // ------------------------------------------------------------------

    @Test
    void createShouldGenerateTokenAndPersist() {
        ProductFirmwareUploadTokenEntity entity = service.create(pid(), "CI", "main", null, person());

        assertNotNull(entity.id);
        assertEquals(24, entity.id.length());
        assertEquals("CI", entity.name);
        assertEquals("main", entity.firmwareName);
        assertTrue(entity.token.startsWith("fwup_"));
        assertEquals(43, entity.token.length() - "fwup_".length());
        assertNull(entity.expireTime);
        assertNull(entity.lastUsedTime);
        assertNotNull(entity.createTime);
        assertEquals("dev-1", entity.creator.id);
        assertEquals(1, repository.updates);
        assertEquals(1, product.firmwareUploadTokens.size());
    }

    @Test
    void createShouldAllowFutureExpireTime() {
        Date future = new Date(System.currentTimeMillis() + 3_600_000);

        ProductFirmwareUploadTokenEntity entity = service.create(pid(), "CI", "main", future, person());

        assertEquals(future, entity.expireTime);
    }

    @Test
    void createShouldRejectPastExpireTime() {
        Date past = new Date(System.currentTimeMillis() - 60_000);

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.create(pid(), "CI", "main", past, person()));

        assertEquals("expireTime must be in the future", e.getMessage());
        assertEquals(0, repository.updates);
    }

    @Test
    void createShouldRejectUnknownFirmware() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.create(pid(), "CI", "missing", null, person()));

        assertEquals("product firmware not found", e.getMessage());
        assertEquals(0, repository.updates);
    }

    @Test
    void createShouldRejectBlankName() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.create(pid(), " ", "main", null, person()));

        assertEquals("name is empty", e.getMessage());
    }

    @Test
    void createShouldRejectBlankFirmwareName() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.create(pid(), "CI", " ", null, person()));

        assertEquals("firmwareName is empty", e.getMessage());
    }

    @Test
    void updateShouldOnlyChangeNameAndExpireTime() {
        ProductFirmwareUploadTokenEntity created = service.create(pid(), "old", "main", null, person());
        Date future = new Date(System.currentTimeMillis() + 3_600_000);

        ProductFirmwareUploadTokenEntity updated = service.update(pid(), created.id, "new", future);

        assertEquals("new", updated.name);
        assertEquals(future, updated.expireTime);
        assertEquals("main", updated.firmwareName);
        assertEquals(created.token, updated.token);
    }

    @Test
    void updateShouldClearExpireTimeWhenNull() {
        Date future = new Date(System.currentTimeMillis() + 3_600_000);
        ProductFirmwareUploadTokenEntity created = service.create(pid(), "CI", "main", future, person());

        ProductFirmwareUploadTokenEntity updated = service.update(pid(), created.id, "CI", null);

        assertNull(updated.expireTime);
    }

    @Test
    void updateShouldRejectUnknownId() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.update(pid(), "missing", "new", null));

        assertEquals("product firmware upload token not found", e.getMessage());
    }

    @Test
    void updateShouldRejectPastExpireTime() {
        ProductFirmwareUploadTokenEntity created = service.create(pid(), "CI", "main", null, person());
        Date past = new Date(System.currentTimeMillis() - 60_000);

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.update(pid(), created.id, "CI", past));

        assertEquals("expireTime must be in the future", e.getMessage());
    }

    @Test
    void deleteShouldRemoveToken() {
        ProductFirmwareUploadTokenEntity created = service.create(pid(), "CI", "main", null, person());

        service.delete(pid(), created.id);

        assertTrue(service.list(pid()).isEmpty());
        assertNull(product.findFirmwareUploadToken(created.id));
    }

    @Test
    void deleteShouldRejectUnknownId() {
        assertThrows(IllegalArgumentException.class, () -> service.delete(pid(), "missing"));
    }

    @Test
    void listShouldReturnEmptyWhenNoTokens() {
        assertTrue(service.list(pid()).isEmpty());
    }

    @Test
    void deletingFirmwareGroupShouldCascadeDeleteTokens() {
        service.create(pid(), "CI", "main", null, person());

        firmwareService.delete(pid(), "main");

        assertTrue(product.firmwareUploadTokens.isEmpty());
    }

    // ------------------------------------------------------------------
    // 上传
    // ------------------------------------------------------------------

    @Test
    void uploadShouldRejectBlankToken() {
        FirmwareUploadException e = assertThrows(FirmwareUploadException.class, () -> upload(" ", "fw.bin", "1.0.0"));

        assertEquals(401, e.status);
        assertEquals("upload token is empty", e.getMessage());
    }

    @Test
    void uploadShouldRejectUnknownToken() {
        FirmwareUploadException e = assertThrows(FirmwareUploadException.class, () -> upload("fwup_unknown", "fw.bin", "1.0.0"));

        assertEquals(401, e.status);
        assertEquals("upload token is invalid", e.getMessage());
    }

    @Test
    void uploadShouldRejectExpiredToken() {
        ProductFirmwareUploadTokenEntity token = createToken(null);
        token.expireTime = new Date(System.currentTimeMillis() - 1000);

        FirmwareUploadException e = assertThrows(FirmwareUploadException.class, () -> upload(token.token, "fw.bin", "1.0.0"));

        assertEquals(401, e.status);
        assertEquals("upload token is expired", e.getMessage());
    }

    @Test
    void uploadShouldRejectWhenFirmwareGroupDeleted() {
        ProductFirmwareUploadTokenEntity token = createToken(null);
        product.firmwares.clear();

        FirmwareUploadException e = assertThrows(FirmwareUploadException.class, () -> upload(token.token, "fw.bin", "1.0.0"));

        assertEquals(404, e.status);
        assertEquals("product firmware not found", e.getMessage());
    }

    @Test
    void uploadShouldRejectMissingFile() {
        ProductFirmwareUploadTokenEntity token = createToken(null);

        FirmwareUploadException e = assertThrows(FirmwareUploadException.class,
                () -> service.upload(token.token, null, null, "1.0.0", "memo", 0));

        assertEquals(400, e.status);
        assertEquals("file is empty", e.getMessage());
    }

    @Test
    void uploadShouldRejectMissingVersionName() {
        ProductFirmwareUploadTokenEntity token = createToken(null);

        FirmwareUploadException e = assertThrows(FirmwareUploadException.class, () -> upload(token.token, "fw.bin", " "));

        assertEquals(400, e.status);
        assertEquals("versionName is empty", e.getMessage());
    }

    @Test
    void uploadShouldRejectDuplicateVersionNameBeforeUploadingBlob() throws Exception {
        ProductFirmwareUploadTokenEntity token = createToken(null);
        upload(token.token, "fw.bin", "1.0.0");

        FirmwareUploadException e = assertThrows(FirmwareUploadException.class, () -> upload(token.token, "fw.bin", "1.0.0"));

        assertEquals(409, e.status);
        assertEquals("product firmware instance already exist", e.getMessage());
        assertEquals(1, service.uploadedPaths.size());
    }

    @Test
    void uploadShouldCreateDevelopmentInstanceAndUpdateLastUsedTime() throws Exception {
        ProductFirmwareUploadTokenEntity token = createToken(null);
        assertEquals(1, repository.updates);

        ProductFirmwareUploadTokenService.UploadResult result = upload(token.token, "system_patch.BIN", "1.0.3");

        ProductFirmwareInstance instance = result.instance();
        assertEquals("1.0.3", instance.version().name());
        assertEquals(1, instance.version().code());
        assertEquals("development", instance.lifecycle().toString());
        assertEquals(ProductFirmware.Type.SIMPLE, instance.type());
        assertEquals(2048L, instance.simple().size());
        assertEquals(MD5, instance.simple().md5());
        assertEquals("memo-1.0.3", instance.simple().memo());
        assertEquals("dev-1", instance.creator().id());
        assertEquals("dev-1", instance.updater().id());

        assertEquals("org-1", result.organizationId());
        assertEquals("dev-1", result.creatorId());

        assertTrue(instance.simple().url().startsWith(
                "https://test-account.blob.core.windows.net/test-container/org-1/product/firmware/"));
        assertTrue(instance.simple().url().endsWith(".bin"));

        assertEquals(1, service.uploadedPaths.size());
        assertTrue(service.uploadedPaths.get(0).startsWith("org-1/product/firmware/"));
        assertTrue(service.uploadedPaths.get(0).endsWith(".bin"));
        // URL 与 blob 路径用同一个 UUID 文件名
        String safeName = service.uploadedPaths.get(0).substring("org-1/product/firmware/".length());
        assertTrue(instance.simple().url().endsWith("/" + safeName));

        assertNotNull(token.lastUsedTime);
        // create 一次 + upload 合并为一次（实例与 lastUsedTime 一起写）
        assertEquals(2, repository.updates);

        ProductFirmwareEntity firmware = product.findFirmware("main");
        assertEquals(1, firmware.instances.size());
    }

    @Test
    void uploadShouldAssignIncrementingVersionCode() throws Exception {
        ProductFirmwareUploadTokenEntity token = createToken(null);
        upload(token.token, "fw.bin", "1.0.0");

        ProductFirmwareUploadTokenService.UploadResult second = upload(token.token, "fw.bin", "1.0.1");

        assertEquals(2, second.instance().version().code());
        assertEquals(2, product.findFirmware("main").instances.size());
    }

    @Test
    void uploadShouldReturn500WhenAzureFails() {
        ProductFirmwareUploadTokenEntity token = createToken(null);
        service.failUpload = true;

        FirmwareUploadException e = assertThrows(FirmwareUploadException.class, () -> upload(token.token, "fw.bin", "1.0.0"));

        assertEquals(500, e.status);
        assertTrue(product.findFirmware("main").instances.isEmpty());
        assertNull(token.lastUsedTime);
        assertEquals(1, repository.updates);
    }

    @Test
    void uploadShouldSucceedWhenTokenNeverExpires() throws Exception {
        ProductFirmwareUploadTokenEntity token = service.create(pid(), "CI", "main", null, person());
        assertNull(token.expireTime);

        ProductFirmwareUploadTokenService.UploadResult result = upload(token.token, "fw.bin", "1.0.0");

        assertNotNull(result.instance());
    }

    // ------------------------------------------------------------------
    // sanitizeFilename
    // ------------------------------------------------------------------

    @Test
    void sanitizeFilenameShouldKeepLowercaseExtension() {
        assertTrue(ProductFirmwareUploadTokenService.sanitizeFilename("system_patch.BIN").matches("[0-9a-f-]{36}\\.bin"));
    }

    @Test
    void sanitizeFilenameShouldHandleNoExtension() {
        assertTrue(ProductFirmwareUploadTokenService.sanitizeFilename("firmware").matches("[0-9a-f-]{36}"));
    }

    @Test
    void sanitizeFilenameShouldIgnoreLeadingOrTrailingDot() {
        assertTrue(ProductFirmwareUploadTokenService.sanitizeFilename(".hidden").matches("[0-9a-f-]{36}"));
        assertTrue(ProductFirmwareUploadTokenService.sanitizeFilename("firmware.").matches("[0-9a-f-]{36}"));
    }

    // ------------------------------------------------------------------

    private ProductFirmwareUploadTokenEntity createToken(Date expireTime) {
        return service.create(pid(), "CI", "main", expireTime, person());
    }

    private ProductFirmwareUploadTokenService.UploadResult upload(String token, String filename, String versionName) throws FirmwareUploadException {
        return service.upload(token, filename, new ByteArrayInputStream(new byte[]{1, 2, 3}), versionName, "memo-" + versionName, 0);
    }

    private String pid() {
        return product.id.toHexString();
    }

    private static Person person() {
        return Person.of("dev-1", "Alice");
    }

    private static ProductEntity productWithFirmware(String firmwareName) {
        ProductEntity product = new ProductEntity();
        product.id = new ObjectId();
        product.basic = new ProductBasicEntity();
        product.basic.organization = "org-1";
        product.firmwares = new ArrayList<>();

        ProductFirmwareEntity firmware = new ProductFirmwareEntity();
        firmware.name = firmwareName;
        firmware.type = "simple";
        firmware.instances = new ArrayList<>();
        product.firmwares.add(firmware);

        return product;
    }

    static class FakeProductRepository extends ProductRepository {

        ProductEntity product;
        int updates;

        FakeProductRepository(ProductEntity product) {
            this.product = product;
        }

        @Override
        public ProductEntity findById(ObjectId id) {
            if (product != null && product.id.equals(id)) {
                return product;
            }
            return null;
        }

        @Override
        public ProductEntity findByUploadToken(String token) {
            if (product == null || product.findFirmwareUploadTokenByToken(token) == null) {
                return null;
            }
            return product;
        }

        @Override
        public ProductEntity update(ProductEntity product) {
            updates++;
            this.product = product;
            return product;
        }
    }

    static class FakeUploadTokenService extends ProductFirmwareUploadTokenService {

        final List<String> uploadedPaths = new ArrayList<>();
        boolean failUpload;

        @Override
        protected Uploaded uploadToAzure(String blobPath, InputStream inputStream) throws FirmwareUploadException {
            if (failUpload) {
                throw new FirmwareUploadException(500, "upload firmware to storage failed");
            }
            uploadedPaths.add(blobPath);
            return new Uploaded(2048L, MD5);
        }
    }
}
