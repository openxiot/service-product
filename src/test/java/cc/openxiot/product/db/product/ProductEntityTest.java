package cc.openxiot.product.db.product;

import static org.junit.jupiter.api.Assertions.*;

import cc.openxiot.product.db.product.controller.ProductControllerEntity;
import cc.openxiot.product.db.product.controller.ProductControllerVersion;
import cc.openxiot.product.db.product.firmware.ProductFirmwareEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareInstanceEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareUploadTokenEntity;
import cc.openxiot.product.db.product.firmware.ProductFirmwareVersion;
import cc.openxiot.product.db.product.instance.ProductInstanceEntity;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProductEntityTest {

    private static final String CONTROLLER_INSTANCE = "urn:xiot-spec:device:lightbulb:00000002:geekcity:lightbulb-v2:2";

    private static ProductControllerEntity controller(String category, int versionCode) {
        ProductControllerEntity controller = new ProductControllerEntity();
        controller.instance = CONTROLLER_INSTANCE;
        controller.category = category;
        controller.version = new ProductControllerVersion("v" + versionCode, versionCode);
        controller.lifecycle = "development";
        return controller;
    }

    @Test
    void findInstanceShouldReturnMatchingVersion() {
        ProductEntity product = new ProductEntity();
        product.instances = new ArrayList<>();
        ProductInstanceEntity v1 = new ProductInstanceEntity();
        v1.version = 1;
        ProductInstanceEntity v2 = new ProductInstanceEntity();
        v2.version = 2;
        product.instances.add(v1);
        product.instances.add(v2);

        ProductInstanceEntity found = product.findInstance(2);
        assertNotNull(found);
        assertEquals(2, found.version);
    }

    @Test
    void findInstanceShouldReturnNullForNonMatchingVersion() {
        ProductEntity product = new ProductEntity();
        product.instances = new ArrayList<>();
        ProductInstanceEntity v1 = new ProductInstanceEntity();
        v1.version = 1;
        product.instances.add(v1);

        assertNull(product.findInstance(99));
    }

    @Test
    void findInstanceShouldReturnNullWhenInstancesIsNull() {
        ProductEntity product = new ProductEntity();
        product.instances = null;

        assertNull(product.findInstance(1));
    }

    @Test
    void deleteInstanceShouldThrowWhenInstanceNotFound() {
        ProductEntity product = new ProductEntity();
        product.instances = new ArrayList<>();

        assertThrows(IllegalArgumentException.class, () -> product.deleteInstance(1));
    }

    @Test
    void deleteInstanceShouldThrowWhenReleased() {
        ProductEntity product = new ProductEntity();
        product.instances = new ArrayList<>();
        ProductInstanceEntity instance = new ProductInstanceEntity();
        instance.version = 1;
        instance.lifecycle = "released";
        product.instances.add(instance);

        assertThrows(IllegalArgumentException.class, () -> product.deleteInstance(1));
    }

    @Test
    void deleteInstanceShouldThrowWhenPreview() {
        ProductEntity product = new ProductEntity();
        product.instances = new ArrayList<>();
        ProductInstanceEntity instance = new ProductInstanceEntity();
        instance.version = 1;
        instance.lifecycle = "preview";
        product.instances.add(instance);

        assertThrows(IllegalArgumentException.class, () -> product.deleteInstance(1));
    }

    @Test
    void updateInstanceLifecycleShouldThrowWhenInstanceNotFound() {
        ProductEntity product = new ProductEntity();
        product.instances = new ArrayList<>();

        assertThrows(IllegalArgumentException.class,
                () -> product.updateInstanceLifecycle(1, cn.geekcity.xiot.spec.lifecycle.Lifecycle.RELEASED, null));
    }

    @Test
    void findControllerShouldMatchInstanceCategoryAndVersionCode() {
        ProductEntity product = new ProductEntity();
        product.controllers = new ArrayList<>();
        product.controllers.add(controller("mobile", 1));
        product.controllers.add(controller("mobile", 2));
        product.controllers.add(controller("desktop", 1));

        assertNotNull(product.findController(CONTROLLER_INSTANCE, "mobile", 2));
        assertEquals(2, product.findController(CONTROLLER_INSTANCE, "mobile", 2).version.code);
        assertNull(product.findController(CONTROLLER_INSTANCE, "mobile", 3));
        assertNull(product.findController(CONTROLLER_INSTANCE, "tablet", 1));
    }

    @Test
    void findControllerShouldNotMatchOtherInstance() {
        ProductEntity product = new ProductEntity();
        product.controllers = new ArrayList<>();
        product.controllers.add(controller("mobile", 1));

        assertNull(product.findController(
                "urn:xiot-spec:device:lightbulb:00000002:geekcity:lightbulb-v2:3", "mobile", 1));
    }

    @Test
    void findControllerShouldReturnNullWhenControllersIsNull() {
        ProductEntity product = new ProductEntity();
        product.controllers = null;

        assertNull(product.findController(CONTROLLER_INSTANCE, "mobile", 1));
    }

    @Test
    void deleteControllerShouldThrowWhenControllerNotFound() {
        ProductEntity product = new ProductEntity();
        product.controllers = new ArrayList<>();

        assertThrows(IllegalArgumentException.class,
                () -> product.deleteController(CONTROLLER_INSTANCE, "mobile", 1));
    }

    @Test
    void deleteControllerShouldThrowWhenReleased() {
        ProductEntity product = new ProductEntity();
        product.controllers = new ArrayList<>();
        ProductControllerEntity released = controller("mobile", 1);
        released.lifecycle = "released";
        product.controllers.add(released);

        assertThrows(IllegalArgumentException.class,
                () -> product.deleteController(CONTROLLER_INSTANCE, "mobile", 1));
    }

    @Test
    void deleteControllerShouldThrowWhenPreview() {
        ProductEntity product = new ProductEntity();
        product.controllers = new ArrayList<>();
        ProductControllerEntity preview = controller("mobile", 1);
        preview.lifecycle = "preview";
        product.controllers.add(preview);

        assertThrows(IllegalArgumentException.class,
                () -> product.deleteController(CONTROLLER_INSTANCE, "mobile", 1));
    }

    @Test
    void updateControllerLifecycleShouldThrowWhenControllerNotFound() {
        ProductEntity product = new ProductEntity();
        product.controllers = new ArrayList<>();

        assertThrows(IllegalArgumentException.class,
                () -> product.updateControllerLifecycle(CONTROLLER_INSTANCE, "mobile", 1,
                        cn.geekcity.xiot.spec.lifecycle.Lifecycle.RELEASED, null));
    }

    private static ProductFirmwareEntity firmware(String name) {
        ProductFirmwareEntity firmware = new ProductFirmwareEntity();
        firmware.name = name;
        return firmware;
    }

    private static ProductFirmwareInstanceEntity firmwareInstance(int code) {
        ProductFirmwareInstanceEntity instance = new ProductFirmwareInstanceEntity();
        instance.version = new ProductFirmwareVersion("v" + code, code);
        instance.lifecycle = "development";
        return instance;
    }


    private static ProductFirmwareUploadTokenEntity uploadToken(String id, String firmwareName, String token) {
        ProductFirmwareUploadTokenEntity entity = new ProductFirmwareUploadTokenEntity();
        entity.id = id;
        entity.firmwareName = firmwareName;
        entity.token = token;
        return entity;
    }

    @Test
    void findFirmwareShouldMatchByName() {
        ProductEntity product = new ProductEntity();
        product.firmwares = new ArrayList<>();
        product.firmwares.add(firmware("main"));
        product.firmwares.add(firmware("boot"));

        assertNotNull(product.findFirmware("boot"));
        assertEquals("boot", product.findFirmware("boot").name);
        assertNull(product.findFirmware("missing"));
    }

    @Test
    void findFirmwareShouldReturnNullWhenFirmwaresIsNull() {
        ProductEntity product = new ProductEntity();
        product.firmwares = null;

        assertNull(product.findFirmware("main"));
    }

    @Test
    void findFirmwareInstanceShouldMatchNameAndCode() {
        ProductEntity product = new ProductEntity();
        product.firmwares = new ArrayList<>();
        ProductFirmwareEntity firmware = firmware("main");
        firmware.instances = new ArrayList<>();
        firmware.instances.add(firmwareInstance(1));
        firmware.instances.add(firmwareInstance(2));
        product.firmwares.add(firmware);

        assertNotNull(product.findFirmwareInstance("main", 2));
        assertEquals(2, product.findFirmwareInstance("main", 2).version.code);
        assertNull(product.findFirmwareInstance("main", 3));
        assertNull(product.findFirmwareInstance("other", 1));
    }

    @Test
    void deleteFirmwareShouldThrowWhenFirmwareNotFound() {
        ProductEntity product = new ProductEntity();
        product.firmwares = new ArrayList<>();

        assertThrows(IllegalArgumentException.class, () -> product.deleteFirmware("main"));
    }

    @Test
    void deleteFirmwareShouldThrowWhenHasInstances() {
        ProductEntity product = new ProductEntity();
        product.firmwares = new ArrayList<>();
        ProductFirmwareEntity firmware = firmware("main");
        firmware.instances = new ArrayList<>();
        firmware.instances.add(firmwareInstance(1));
        product.firmwares.add(firmware);

        assertThrows(IllegalArgumentException.class, () -> product.deleteFirmware("main"));
    }

    @Test
    void deleteFirmwareShouldRemoveWhenNoInstances() {
        ProductEntity product = new ProductEntity();
        product.firmwares = new ArrayList<>();
        product.firmwares.add(firmware("main"));

        product.deleteFirmware("main");

        assertTrue(product.firmwares.isEmpty());
    }

    @Test
    void deleteFirmwareInstanceShouldThrowWhenNotFound() {
        ProductEntity product = new ProductEntity();
        product.firmwares = new ArrayList<>();
        product.firmwares.add(firmware("main"));

        assertThrows(IllegalArgumentException.class, () -> product.deleteFirmwareInstance("main", 1));
    }

    @Test
    void deleteFirmwareInstanceShouldThrowWhenReleased() {
        ProductEntity product = new ProductEntity();
        product.firmwares = new ArrayList<>();
        ProductFirmwareEntity firmware = firmware("main");
        firmware.instances = new ArrayList<>();
        ProductFirmwareInstanceEntity released = firmwareInstance(1);
        released.lifecycle = "released";
        firmware.instances.add(released);
        product.firmwares.add(firmware);

        assertThrows(IllegalArgumentException.class, () -> product.deleteFirmwareInstance("main", 1));
    }

    @Test
    void deleteFirmwareInstanceShouldRemove() {
        ProductEntity product = new ProductEntity();
        product.firmwares = new ArrayList<>();
        ProductFirmwareEntity firmware = firmware("main");
        firmware.instances = new ArrayList<>();
        firmware.instances.add(firmwareInstance(1));
        product.firmwares.add(firmware);

        product.deleteFirmwareInstance("main", 1);

        assertTrue(firmware.instances.isEmpty());
    }

    @Test
    void updateFirmwareInstanceLifecycleShouldThrowWhenNotFound() {
        ProductEntity product = new ProductEntity();
        product.firmwares = new ArrayList<>();

        assertThrows(IllegalArgumentException.class,
                () -> product.updateFirmwareInstanceLifecycle("main", 1,
                        cn.geekcity.xiot.spec.lifecycle.Lifecycle.RELEASED, null));
    }

    // ------------------------------------------------------------------
    // 固件上传 Token
    // ------------------------------------------------------------------

    @Test
    void findFirmwareUploadTokenShouldReturnNullWhenTokensIsNull() {
        ProductEntity product = new ProductEntity();

        assertNull(product.findFirmwareUploadToken("id-1"));
        assertNull(product.findFirmwareUploadTokenByToken("fwup_x"));
    }

    @Test
    void findFirmwareUploadTokenShouldMatchById() {
        ProductEntity product = new ProductEntity();
        product.firmwareUploadTokens = new ArrayList<>();
        product.firmwareUploadTokens.add(uploadToken("id-1", "main", "fwup_a"));
        product.firmwareUploadTokens.add(uploadToken("id-2", "main", "fwup_b"));

        ProductFirmwareUploadTokenEntity found = product.findFirmwareUploadToken("id-2");

        assertNotNull(found);
        assertEquals("fwup_b", found.token);
    }

    @Test
    void findFirmwareUploadTokenByTokenShouldMatchByToken() {
        ProductEntity product = new ProductEntity();
        product.firmwareUploadTokens = new ArrayList<>();
        product.firmwareUploadTokens.add(uploadToken("id-1", "main", "fwup_a"));
        product.firmwareUploadTokens.add(uploadToken("id-2", "boot", "fwup_b"));

        ProductFirmwareUploadTokenEntity found = product.findFirmwareUploadTokenByToken("fwup_b");

        assertNotNull(found);
        assertEquals("id-2", found.id);
        assertNull(product.findFirmwareUploadTokenByToken("fwup_none"));
        assertNull(product.findFirmwareUploadTokenByToken(null));
    }

    @Test
    void deleteFirmwareUploadTokenShouldRemove() {
        ProductEntity product = new ProductEntity();
        product.firmwareUploadTokens = new ArrayList<>();
        product.firmwareUploadTokens.add(uploadToken("id-1", "main", "fwup_a"));
        product.firmwareUploadTokens.add(uploadToken("id-2", "main", "fwup_b"));

        product.deleteFirmwareUploadToken("id-1");

        assertEquals(1, product.firmwareUploadTokens.size());
        assertNull(product.findFirmwareUploadToken("id-1"));
        assertNotNull(product.findFirmwareUploadToken("id-2"));
    }

    @Test
    void deleteFirmwareUploadTokenShouldThrowWhenNotFound() {
        ProductEntity product = new ProductEntity();
        product.firmwareUploadTokens = new ArrayList<>();

        assertThrows(IllegalArgumentException.class, () -> product.deleteFirmwareUploadToken("id-1"));
    }

    @Test
    void deleteFirmwareUploadTokensShouldRemoveOnlyMatchingFirmware() {
        ProductEntity product = new ProductEntity();
        product.firmwareUploadTokens = new ArrayList<>();
        product.firmwareUploadTokens.add(uploadToken("id-1", "main", "fwup_a"));
        product.firmwareUploadTokens.add(uploadToken("id-2", "main", "fwup_b"));
        product.firmwareUploadTokens.add(uploadToken("id-3", "boot", "fwup_c"));

        product.deleteFirmwareUploadTokens("main");

        assertEquals(1, product.firmwareUploadTokens.size());
        assertEquals("id-3", product.firmwareUploadTokens.get(0).id);
    }

    @Test
    void deleteFirmwareUploadTokensShouldTolerateNullList() {
        ProductEntity product = new ProductEntity();
        product.firmwareUploadTokens = null;

        product.deleteFirmwareUploadTokens("main");

        assertNull(product.firmwareUploadTokens);
    }

    @Test
    void uploadTokenShouldNeverExpireWhenExpireTimeIsNull() {
        ProductFirmwareUploadTokenEntity token = uploadToken("id-1", "main", "fwup_a");

        assertFalse(token.isExpired(new Date()));
    }

    @Test
    void uploadTokenShouldNotBeExpiredBeforeExpireTime() {
        ProductFirmwareUploadTokenEntity token = uploadToken("id-1", "main", "fwup_a");
        token.expireTime = new Date(10_000L);

        assertFalse(token.isExpired(new Date(9_999L)));
    }

    @Test
    void uploadTokenShouldBeExpiredAtOrAfterExpireTime() {
        ProductFirmwareUploadTokenEntity token = uploadToken("id-1", "main", "fwup_a");
        token.expireTime = new Date(10_000L);

        assertTrue(token.isExpired(new Date(10_000L)));
        assertTrue(token.isExpired(new Date(10_001L)));
    }
}
