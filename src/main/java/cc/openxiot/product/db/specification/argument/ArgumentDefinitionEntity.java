package cc.openxiot.product.db.specification.argument;

import io.quarkus.runtime.annotations.RegisterForReflection;

/**
 * 对应 {@link cn.geekcity.xiot.spec.definition.ArgumentDefinition}，
 * 完整保存参数的属性 URN 与重复次数（minRepeat / maxRepeat）。
 */
@RegisterForReflection
public class ArgumentDefinitionEntity {

    /**
     * 参数属性 URN。新数据写入完整 URN（保留 value 等段）；
     * 历史数据只有属性名（不含冒号），读取时按命名空间解析。
     */
    public String type;

    public int minRepeat = 1;

    public int maxRepeat = 1;

    public ArgumentDefinitionEntity() {
    }

    public ArgumentDefinitionEntity(String type) {
        this(type, 1, 1);
    }

    public ArgumentDefinitionEntity(String type, int minRepeat, int maxRepeat) {
        this.type = type;
        this.minRepeat = minRepeat;
        this.maxRepeat = maxRepeat;
    }
}
