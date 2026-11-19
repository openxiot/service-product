package cc.openxiot.product.db.product.firmware;

import cc.openxiot.common.person.Person;
import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * 固件的一个发布版本实例，内嵌在 ProductFirmwareEntity.instances 中。
 * 由 version.code 唯一确定。
 */
@RegisterForReflection
public class ProductFirmwareInstanceEntity {

    public String lifecycle;

    public ProductFirmwareVersion version;

    public int minUpgradeVersionCode;

    // 实例类型：simple / combination（对应 ProductFirmware.Type）
    public String type;

    public ProductFirmwareSimpleEntity simple;

    public Person creator;

    public Person updater;
}