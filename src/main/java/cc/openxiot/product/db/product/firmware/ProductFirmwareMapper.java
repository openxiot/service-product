package cc.openxiot.product.db.product.firmware;

import cc.openxiot.common.person.PersonConvertor;
import cn.geekcity.xiot.spec.product.firmware.ProductFirmware;

public class ProductFirmwareMapper {

    public static ProductFirmwareEntity toEntity(ProductFirmware firmware) {
        if (firmware == null) {
            return null;
        }

        ProductFirmwareEntity entity = new ProductFirmwareEntity();
        entity.name = firmware.name();
        entity.description = firmware.description();
        entity.type = (firmware.type() == null ? ProductFirmware.Type.SIMPLE : firmware.type()).toString();
        entity.creator = PersonConvertor.of(firmware.creator());
        entity.updater = PersonConvertor.of(firmware.updater());
        return entity;
    }

    public static ProductFirmware toFirmware(ProductFirmwareEntity entity) {
        if (entity == null) {
            return null;
        }

        ProductFirmware firmware = new ProductFirmware()
                .name(entity.name)
                .description(entity.description)
                .type(typeOf(entity.type));

        if (entity.creator != null && entity.creator.timestamp != null) {
            firmware.creator(PersonConvertor.toCreator(entity.creator));
        }

        firmware.updater(PersonConvertor.toUpdater(entity.updater));

        return firmware;
    }

    // ProductFirmware.Type.of 对 null 会 NPE，历史数据可能缺 type，兜底 SIMPLE
    private static ProductFirmware.Type typeOf(String type) {
        if (type == null) {
            return ProductFirmware.Type.SIMPLE;
        }

        return ProductFirmware.Type.of(type);
    }
}