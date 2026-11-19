package cc.openxiot.product.db.product.firmware;

import cc.openxiot.common.person.Person;
import io.quarkus.runtime.annotations.RegisterForReflection;

import java.util.List;

/**
 * 产品固件，内嵌在 ProductEntity.firmwares 中。
 * 由 name 唯一确定；每个固件名下挂一组版本实例（instances）。
 */
@RegisterForReflection
public class ProductFirmwareEntity {

    public String name;

    public String description;

    // 固件类型：simple / combination（对应 ProductFirmware.Type）
    public String type;

    public Person creator;

    public Person updater;

    public List<ProductFirmwareInstanceEntity> instances;
}