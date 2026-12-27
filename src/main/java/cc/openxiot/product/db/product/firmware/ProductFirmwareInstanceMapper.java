package cc.openxiot.product.db.product.firmware;

import cc.openxiot.common.person.PersonConvertor;
import cn.geekcity.xiot.spec.lifecycle.Lifecycle;
import cn.geekcity.xiot.spec.product.firmware.ProductFirmware;
import cn.geekcity.xiot.spec.product.firmware.ProductFirmwareInstance;
import cn.geekcity.xiot.spec.version.GenericVersion;

public class ProductFirmwareInstanceMapper {

    public static ProductFirmwareInstanceEntity toEntity(ProductFirmwareInstance instance) {
        return toEntity(instance, null, null);
    }

    public static ProductFirmwareInstanceEntity toEntity(ProductFirmwareInstance instance, String sha256) {
        return toEntity(instance, sha256, null);
    }

    public static ProductFirmwareInstanceEntity toEntity(ProductFirmwareInstance instance, String sha256, String releaseNote) {
        if (instance == null) {
            return null;
        }

        ProductFirmwareInstanceEntity entity = new ProductFirmwareInstanceEntity();
        entity.lifecycle = normalize(instance.lifecycle());
        entity.version = new ProductFirmwareVersion(instance.version().name(), instance.version().code());
        entity.minUpgradeVersionCode = instance.minUpgradeVersionCode();
        entity.type = (instance.type() == null ? ProductFirmware.Type.SIMPLE : instance.type()).toString();
        entity.simple = toSimple(instance.simple(), sha256, releaseNote);
        entity.creator = PersonConvertor.of(instance.creator());
        entity.updater = PersonConvertor.of(instance.updater());
        return entity;
    }

    public static ProductFirmwareInstance toInstance(ProductFirmwareInstanceEntity entity) {
        if (entity == null) {
            return null;
        }

        ProductFirmwareInstance instance = new ProductFirmwareInstance()
                .lifecycle(normalize(entity.lifecycle))
                .version(versionOf(entity.version))
                .minUpgradeVersionCode(entity.minUpgradeVersionCode)
                .type(typeOf(entity.type));

        if (entity.simple != null) {
            instance.simple(new ProductFirmwareInstance.FirmwareSimple()
                    .memo(entity.simple.memo)
                    .url(entity.simple.url)
                    .size(entity.simple.size)
                    .md5(entity.simple.md5));
        }

        if (entity.creator != null && entity.creator.timestamp != null) {
            instance.creator(PersonConvertor.toCreator(entity.creator));
        }

        instance.updater(PersonConvertor.toUpdater(entity.updater));

        return instance;
    }

    // ProductFirmware.Type.of 对 null 会 NPE，历史数据可能缺 type，兜底 SIMPLE
    private static ProductFirmware.Type typeOf(String type) {
        if (type == null) {
            return ProductFirmware.Type.SIMPLE;
        }

        return ProductFirmware.Type.of(type);
    }

    private static ProductFirmwareSimpleEntity toSimple(ProductFirmwareInstance.FirmwareSimple simple, String sha256, String releaseNote) {
        if (simple == null) {
            return null;
        }

        ProductFirmwareSimpleEntity entity = new ProductFirmwareSimpleEntity();
        entity.memo = simple.memo();
        entity.releaseNote = releaseNote;
        entity.url = simple.url();
        entity.size = simple.size();
        entity.md5 = simple.md5();
        entity.sha256 = sha256;
        return entity;
    }

    // entity.version 可能为 null（历史库旧字段），兜底返回空版本，避免 NPE
    private static GenericVersion versionOf(ProductFirmwareVersion version) {
        if (version == null) {
            return new GenericVersion().name(null).code(0);
        }
        return new GenericVersion().name(version.name).code(version.code);
    }

    private static String normalize(Lifecycle lifecycle) {
        Lifecycle value = lifecycle == null || lifecycle == Lifecycle.UNDEFINED ? Lifecycle.DEVELOPMENT : lifecycle;
        return value.toString();
    }

    private static String normalize(String lifecycle) {
        return normalize(Lifecycle.of(lifecycle));
    }
}