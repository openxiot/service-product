package cc.openxiot.product.db.specification.event;

import cc.openxiot.product.db.specification.argument.ArgumentDefinitionEntity;
import cc.openxiot.product.db.specification.SpecificationEntity;
import cn.geekcity.xiot.spec.definition.ArgumentDefinition;
import cn.geekcity.xiot.spec.definition.EventDefinition;
import cn.geekcity.xiot.spec.definition.urn.EventType;
import cn.geekcity.xiot.spec.definition.urn.PropertyType;

import java.util.List;

public class EventDefinitionMapper {

    public static EventDefinitionEntity toEntity(EventDefinition definition) {
        if (definition == null) {
            return null;
        }

        EventDefinitionEntity entity = new EventDefinitionEntity();
        entity.code = definition.type().name();
        entity.value = definition.type().value();
        entity.description = definition.description();
        entity.arguments = definition.arguments().stream()
                .map(x -> new ArgumentDefinitionEntity(x.type().toString(), x.minRepeat(), x.maxRepeat()))
                .toList();
        entity.lifecycle = definition.lifecycle().toString();

        return entity;
    }

    public static EventDefinition toDefinition(SpecificationEntity spec, EventDefinitionEntity entity) {
        if (entity == null) {
            return null;
        }

        EventType type = new EventType(spec.namespace.code, entity.code, entity.value);
        List<ArgumentDefinition> arguments = toArguments(spec, entity.arguments);

        EventDefinition def = new EventDefinition(type, entity.description, arguments);
        def.lifecycle(entity.lifecycle);
        return def;
    }

    private static List<ArgumentDefinition> toArguments(SpecificationEntity spec,
                                                        List<ArgumentDefinitionEntity> arguments) {
        if (arguments == null) {
            return List.of();
        }

        return arguments.stream()
                .map(x -> new ArgumentDefinition(toPropertyType(spec, x.type), x.minRepeat, x.maxRepeat))
                .toList();
    }

    /**
     * 新数据存完整 URN；历史数据只有属性名（不含冒号），按规范内属性解析。
     */
    private static PropertyType toPropertyType(SpecificationEntity spec, String property) {
        if (property != null && property.contains(":")) {
            return PropertyType.parse(property);
        }

        return spec.getPropertyType(property);
    }
}
