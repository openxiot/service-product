package cc.openxiot.product.db.product.firmware;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Date;

import cc.openxiot.common.person.Person;
import cn.geekcity.xiot.spec.lifecycle.Lifecycle;
import cn.geekcity.xiot.spec.product.firmware.ProductFirmware;
import cn.geekcity.xiot.spec.product.firmware.ProductFirmwareInstance;
import cn.geekcity.xiot.spec.version.GenericVersion;
import org.junit.jupiter.api.Test;

class ProductFirmwareMapperTest {

    private static ProductFirmware firmware() {
        return new ProductFirmware()
                .name("main")
                .description("主固件")
                .type(ProductFirmware.Type.SIMPLE);
    }

    private static ProductFirmwareEntity firmwareEntity() {
        ProductFirmwareEntity entity = new ProductFirmwareEntity();
        entity.name = "main";
        entity.description = "主固件";
        entity.type = "simple";
        entity.creator = person("creator-1", "Alice");
        entity.updater = person("updater-1", "Bob");
        return entity;
    }

    private static ProductFirmwareInstance instance(int code) {
        return new ProductFirmwareInstance()
                .lifecycle(Lifecycle.DEVELOPMENT)
                .version(new GenericVersion().name("1.0.0").code(code))
                .minUpgradeVersionCode(1)
                .type(ProductFirmware.Type.SIMPLE)
                .simple(new ProductFirmwareInstance.FirmwareSimple()
                        .memo("memo")
                        .url("https://cdn/fw.bin")
                        .size(1024L)
                        .md5("abc123"));
    }

    private static ProductFirmwareInstanceEntity instanceEntity(int code) {
        ProductFirmwareInstanceEntity entity = new ProductFirmwareInstanceEntity();
        entity.lifecycle = "development";
        entity.version = new ProductFirmwareVersion("1.0.0", code);
        entity.minUpgradeVersionCode = 1;
        entity.type = "simple";
        entity.simple = new ProductFirmwareSimpleEntity();
        entity.simple.memo = "memo";
        entity.simple.url = "https://cdn/fw.bin";
        entity.simple.size = 1024L;
        entity.simple.md5 = "abc123";
        entity.simple.sha256 = "def456";
        entity.simple.releaseNote = "release-note";
        entity.creator = person("creator-1", "Alice");
        entity.updater = person("updater-1", "Bob");
        return entity;
    }

    private static Person person(String id, String name) {
        Person person = new Person();
        person.id = id;
        person.name = name;
        person.timestamp = new Date(1000L);
        return person;
    }

    // ------------------------------------------------------------------
    // 固件
    // ------------------------------------------------------------------

    @Test
    void shouldMapFirmwareToEntity() {
        ProductFirmwareEntity mapped = ProductFirmwareMapper.toEntity(firmware());

        assertNotNull(mapped);
        assertEquals("main", mapped.name);
        assertEquals("主固件", mapped.description);
        assertEquals("simple", mapped.type);
    }

    @Test
    void shouldMapEntityToFirmware() {
        ProductFirmware firmware = ProductFirmwareMapper.toFirmware(firmwareEntity());

        assertNotNull(firmware);
        assertEquals("main", firmware.name());
        assertEquals("主固件", firmware.description());
        assertEquals(ProductFirmware.Type.SIMPLE, firmware.type());
        assertEquals("creator-1", firmware.creator().id());
        assertEquals("updater-1", firmware.updater().id());
    }

    @Test
    void shouldRoundTripFirmware() {
        ProductFirmware back = ProductFirmwareMapper.toFirmware(ProductFirmwareMapper.toEntity(firmware()));

        assertEquals("main", back.name());
        assertEquals("simple", back.type().toString());
    }

    @Test
    void shouldReturnNullForNullFirmware() {
        assertNull(ProductFirmwareMapper.toFirmware(null));
        assertNull(ProductFirmwareMapper.toEntity(null));
    }

    @Test
    void shouldTolerateMissingType() {
        ProductFirmwareEntity entity = firmwareEntity();
        entity.type = null;

        assertEquals(ProductFirmware.Type.SIMPLE, ProductFirmwareMapper.toFirmware(entity).type());
    }

    // ------------------------------------------------------------------
    // 固件实例
    // ------------------------------------------------------------------

    @Test
    void shouldMapInstanceToEntity() {
        ProductFirmwareInstanceEntity mapped = ProductFirmwareInstanceMapper.toEntity(instance(3));

        assertNotNull(mapped);
        assertEquals("development", mapped.lifecycle);
        assertEquals("1.0.0", mapped.version.name);
        assertEquals(3, mapped.version.code);
        assertEquals(1, mapped.minUpgradeVersionCode);
        assertEquals("simple", mapped.type);
        assertEquals("https://cdn/fw.bin", mapped.simple.url);
        assertEquals(1024L, mapped.simple.size);
        assertEquals("abc123", mapped.simple.md5);
    }

    @Test
    void shouldMapInstanceToEntityWithSha256() {
        ProductFirmwareInstanceEntity mapped = ProductFirmwareInstanceMapper.toEntity(instance(3), "def456");

        assertEquals("abc123", mapped.simple.md5);
        assertEquals("def456", mapped.simple.sha256);
        assertNull(mapped.simple.releaseNote);
    }

    @Test
    void shouldMapInstanceToEntityWithReleaseNote() {
        ProductFirmwareInstanceEntity mapped = ProductFirmwareInstanceMapper.toEntity(instance(3), "def456", "release-note");

        assertEquals("def456", mapped.simple.sha256);
        assertEquals("release-note", mapped.simple.releaseNote);
    }

    @Test
    void shouldMapEntityToInstance() {
        ProductFirmwareInstance instance = ProductFirmwareInstanceMapper.toInstance(instanceEntity(5));

        assertNotNull(instance);
        assertEquals("development", instance.lifecycle().toString());
        assertEquals("1.0.0", instance.version().name());
        assertEquals(5, instance.version().code());
        assertEquals(1, instance.minUpgradeVersionCode());
        assertEquals(ProductFirmware.Type.SIMPLE, instance.type());
        assertNotNull(instance.simple());
        assertEquals("https://cdn/fw.bin", instance.simple().url());
        assertEquals(1024L, instance.simple().size());
        assertEquals("abc123", instance.simple().md5());
        assertEquals("creator-1", instance.creator().id());
    }

    @Test
    void shouldRoundTripInstance() {
        ProductFirmwareInstance back = ProductFirmwareInstanceMapper.toInstance(ProductFirmwareInstanceMapper.toEntity(instance(7)));

        assertEquals(7, back.version().code());
        assertEquals("1.0.0", back.version().name());
        assertEquals("development", back.lifecycle().toString());
        assertNotNull(back.simple());
    }

    @Test
    void shouldReturnNullForNullInstance() {
        assertNull(ProductFirmwareInstanceMapper.toInstance(null));
        assertNull(ProductFirmwareInstanceMapper.toEntity(null));
    }

    @Test
    void shouldOmitSimpleWhenNull() {
        ProductFirmwareInstanceEntity entity = instanceEntity(1);
        entity.simple = null;

        assertNull(ProductFirmwareInstanceMapper.toInstance(entity).simple());
    }

    // 旧库里的固件实例可能没有 version 内嵌对象，toInstance 要兜底返回空版本而不是 NPE
    @Test
    void shouldTolerateMissingVersion() {
        ProductFirmwareInstanceEntity entity = instanceEntity(1);
        entity.version = null;

        ProductFirmwareInstance instance = ProductFirmwareInstanceMapper.toInstance(entity);

        assertNotNull(instance.version());
        assertEquals(0, instance.version().code());
        assertNull(instance.version().name());
    }
}