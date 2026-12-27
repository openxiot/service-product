package cc.openxiot.product.api.product.firmware;

import cc.openxiot.product.db.product.ProductEntity;
import cc.openxiot.product.db.product.ProductRepository;
import cc.openxiot.product.db.product.firmware.ProductFirmwareEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareInstanceEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareSimpleEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareVersion;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class ProductFirmwareServiceLatestTest {

    private ProductEntity product;
    private ProductFirmwareService service;

    @BeforeEach
    void setUp() {
        product = new ProductEntity();
        product.id = new ObjectId();
        product.firmwares = new ArrayList<>();

        service = new ProductFirmwareService();
        service.repository = new FakeProductRepository(product);
    }

    @Test
    void latestShouldReturnNewestReleasedSimpleVersion() {
        ProductFirmwareEntity firmware = addFirmware("main");
        addInstance(firmware, "0.1.0", 1, "released", "simple", 0, "https://example.com/1.bin");
        addInstance(firmware, "0.2.0", 2, "released", "simple", 0, "https://example.com/2.bin");
        addInstance(firmware, "0.3.0", 3, "development", "simple", 0, "https://example.com/3.bin");

        ProductFirmwareService.LatestFirmware latest = service.latest(pid(), "main", "0.1.0");

        assertEquals(1, latest.hasUpdate());
        assertEquals("0.2.0", latest.newVersion());
        assertEquals(2, latest.newVersionCode());
        assertEquals("https://example.com/2.bin", latest.url());
        assertEquals(2048L, latest.size());
        assertEquals("md5-0.2.0", latest.md5());
        assertEquals("sha256-0.2.0", latest.sha256());
        assertEquals("memo-0.2.0", latest.memo());
        assertEquals("release-0.2.0", latest.releaseNote());
    }

    @Test
    void latestShouldReturnNoUpdateWhenCurrentIsNewest() {
        ProductFirmwareEntity firmware = addFirmware("main");
        addInstance(firmware, "0.1.0", 1, "released", "simple", 0, "https://example.com/1.bin");
        addInstance(firmware, "0.2.0", 2, "released", "simple", 0, "https://example.com/2.bin");

        ProductFirmwareService.LatestFirmware latest = service.latest(pid(), "main", "0.2.0");

        assertEquals(0, latest.hasUpdate());
        assertNull(latest.newVersion());
    }

    @Test
    void latestShouldIgnorePreviewDevelopmentAndCombination() {
        ProductFirmwareEntity firmware = addFirmware("main");
        addInstance(firmware, "0.1.0", 1, "released", "simple", 0, "https://example.com/1.bin");
        addInstance(firmware, "0.2.0", 2, "preview", "simple", 0, "https://example.com/2.bin");
        addInstance(firmware, "0.3.0", 3, "development", "simple", 0, "https://example.com/3.bin");
        addInstance(firmware, "0.4.0", 4, "released", "combination", 0, "https://example.com/4.bin");

        ProductFirmwareService.LatestFirmware latest = service.latest(pid(), "main", "0.1.0");

        assertEquals(0, latest.hasUpdate());
    }

    @Test
    void latestShouldSkipVersionWhenCurrentBelowMinUpgradeVersionCode() {
        ProductFirmwareEntity firmware = addFirmware("main");
        addInstance(firmware, "0.1.0", 1, "released", "simple", 0, "https://example.com/1.bin");
        addInstance(firmware, "0.2.0", 2, "released", "simple", 0, "https://example.com/2.bin");
        addInstance(firmware, "0.3.0", 3, "released", "simple", 2, "https://example.com/3.bin");

        ProductFirmwareService.LatestFirmware latest = service.latest(pid(), "main", "0.1.0");

        assertEquals(1, latest.hasUpdate());
        assertEquals("0.2.0", latest.newVersion());
        assertEquals(2, latest.newVersionCode());
    }

    @Test
    void latestShouldPickHighestEligibleVersion() {
        ProductFirmwareEntity firmware = addFirmware("main");
        addInstance(firmware, "0.1.0", 1, "released", "simple", 0, "https://example.com/1.bin");
        addInstance(firmware, "0.2.0", 2, "released", "simple", 1, "https://example.com/2.bin");
        addInstance(firmware, "0.3.0", 3, "released", "simple", 2, "https://example.com/3.bin");

        ProductFirmwareService.LatestFirmware latest = service.latest(pid(), "main", "0.2.0");

        assertEquals(1, latest.hasUpdate());
        assertEquals("0.3.0", latest.newVersion());
        assertEquals(3, latest.newVersionCode());
    }

    @Test
    void latestShouldOnlySearchNamedFirmwareGroup() {
        ProductFirmwareEntity main = addFirmware("main");
        addInstance(main, "0.1.0", 1, "released", "simple", 0, "https://example.com/main-1.bin");
        addInstance(main, "0.2.0", 2, "released", "simple", 0, "https://example.com/main-2.bin");

        ProductFirmwareEntity aux = addFirmware("aux");
        addInstance(aux, "0.1.0", 1, "released", "simple", 0, "https://example.com/aux-1.bin");
        addInstance(aux, "9.0.0", 9, "released", "simple", 0, "https://example.com/aux-9.bin");

        ProductFirmwareService.LatestFirmware latest = service.latest(pid(), "main", "0.1.0");

        assertEquals(1, latest.hasUpdate());
        assertEquals("0.2.0", latest.newVersion());
        assertEquals("https://example.com/main-2.bin", latest.url());

        ProductFirmwareService.LatestFirmware auxLatest = service.latest(pid(), "aux", "0.1.0");

        assertEquals(1, auxLatest.hasUpdate());
        assertEquals("9.0.0", auxLatest.newVersion());
        assertEquals("https://example.com/aux-9.bin", auxLatest.url());
    }

    @Test
    void latestShouldFallbackWithinNamedFirmwareGroupWhenCurrentVersionUnknown() {
        ProductFirmwareEntity main = addFirmware("main");
        addInstance(main, "0.1.0", 1, "released", "simple", 0, "https://example.com/main-1.bin");
        addInstance(main, "0.2.0", 2, "released", "simple", 0, "https://example.com/main-2.bin");

        ProductFirmwareEntity aux = addFirmware("aux");
        addInstance(aux, "9.0.0", 9, "released", "simple", 0, "https://example.com/aux-9.bin");

        ProductFirmwareService.LatestFirmware latest = service.latest(pid(), "main", "old-deleted");

        assertEquals(1, latest.hasUpdate());
        assertEquals("0.2.0", latest.newVersion());
        assertEquals("https://example.com/main-2.bin", latest.url());
    }

    @Test
    void latestShouldFallbackToLatestReleasedWhenCurrentVersionUnknown() {
        ProductFirmwareEntity firmware = addFirmware("main");
        addInstance(firmware, "0.1.0", 1, "released", "simple", 0, "https://example.com/1.bin");
        addInstance(firmware, "0.2.0", 2, "released", "simple", 0, "https://example.com/2.bin");

        ProductFirmwareService.LatestFirmware latest = service.latest(pid(), "main", "old-deleted");

        assertEquals(1, latest.hasUpdate());
        assertEquals("0.2.0", latest.newVersion());
    }

    @Test
    void latestShouldReturnNoUpdateWhenNoReleasedVersion() {
        ProductFirmwareEntity firmware = addFirmware("main");
        addInstance(firmware, "0.1.0", 1, "development", "simple", 0, "https://example.com/1.bin");

        ProductFirmwareService.LatestFirmware latest = service.latest(pid(), "main", "0.1.0");

        assertEquals(0, latest.hasUpdate());
    }

    @Test
    void latestShouldRejectBlankName() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.latest(pid(), " ", "0.1.0"));
        assertEquals("name is empty", e.getMessage());
    }

    @Test
    void latestShouldRejectUnknownFirmware() {
        addFirmware("main");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.latest(pid(), "aux", "0.1.0"));
        assertEquals("product firmware not found", e.getMessage());
    }

    @Test
    void latestShouldRejectBlankCurrentVersion() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.latest(pid(), "main", " "));
        assertEquals("currentVersion is empty", e.getMessage());
    }

    @Test
    void latestShouldRejectUnknownProduct() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.latest(new ObjectId().toHexString(), "main", "0.1.0"));
        assertEquals("product not found", e.getMessage());
    }

    // ------------------------------------------------------------------

    private String pid() {
        return product.id.toHexString();
    }

    private ProductFirmwareEntity addFirmware(String name) {
        ProductFirmwareEntity firmware = new ProductFirmwareEntity();
        firmware.name = name;
        firmware.type = "simple";
        firmware.instances = new ArrayList<>();
        product.firmwares.add(firmware);
        return firmware;
    }

    private static void addInstance(ProductFirmwareEntity firmware, String versionName, int versionCode,
                                    String lifecycle, String type, int minUpgradeVersionCode, String url) {
        ProductFirmwareInstanceEntity instance = new ProductFirmwareInstanceEntity();
        instance.lifecycle = lifecycle;
        instance.version = new ProductFirmwareVersion(versionName, versionCode);
        instance.minUpgradeVersionCode = minUpgradeVersionCode;
        instance.type = type;
        instance.simple = new ProductFirmwareSimpleEntity();
        instance.simple.memo = "memo-" + versionName;
        instance.simple.releaseNote = "release-" + versionName;
        instance.simple.url = url;
        instance.simple.size = 2048L;
        instance.simple.md5 = "md5-" + versionName;
        instance.simple.sha256 = "sha256-" + versionName;
        firmware.instances.add(instance);
    }

    static class FakeProductRepository extends ProductRepository {

        final ProductEntity product;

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
    }
}
