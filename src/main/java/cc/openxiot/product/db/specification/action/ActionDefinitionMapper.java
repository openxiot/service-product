package cc.openxiot.product.db.specification.action;

import cc.openxiot.product.db.specification.argument.ArgumentDefinitionEntity;
import cn.geekcity.xiot.spec.definition.ActionDefinition;
import cn.geekcity.xiot.spec.definition.ArgumentDefinition;
import cn.geekcity.xiot.spec.definition.urn.ActionType;
import cn.geekcity.xiot.spec.definition.urn.PropertyType;

import java.util.List;

public class ActionDefinitionMapper {

    public static ActionDefinitionEntity toEntity(ActionDefinition definition) {
        if (definition == null) {
            return null;
        }

        ActionDefinitionEntity entity = new ActionDefinitionEntity();
        entity.code = definition.type().name();
        entity.value = definition.type().value();
        entity.description = definition.description();
        entity.in = toEntities(definition.in());
        entity.out = toEntities(definition.out());
        entity.lifecycle = definition.lifecycle().toString();

        return entity;
    }

    public static ActionDefinition toDefinition(String ns, ActionDefinitionEntity entity) {
        if (entity == null) {
            return null;
        }

        ActionType type = new ActionType(ns, entity.code, entity.value);
        List<ArgumentDefinition> in = toArguments(ns, entity.in);
        List<ArgumentDefinition> out = toArguments(ns, entity.out);

        ActionDefinition def = new ActionDefinition(type, entity.description, in, out);
        def.lifecycle(entity.lifecycle);
        return def;
    }

    private static List<ArgumentDefinitionEntity> toEntities(List<ArgumentDefinition> arguments) {
        return arguments.stream()
                .map(x -> new ArgumentDefinitionEntity(x.type().toString(), x.minRepeat(), x.maxRepeat()))
                .toList();
    }

    private static List<ArgumentDefinition> toArguments(String ns, List<ArgumentDefinitionEntity> arguments) {
        if (arguments == null) {
            return List.of();
        }

        return arguments.stream()
                .map(x -> new ArgumentDefinition(toPropertyType(ns, x.type), x.minRepeat, x.maxRepeat))
                .toList();
    }

    /**
     * 新数据存完整 URN；历史数据只有属性名（不含冒号）。
     */
    private static PropertyType toPropertyType(String ns, String property) {
        if (property != null && property.contains(":")) {
            return PropertyType.parse(property);
        }

        return new PropertyType(ns, property, 0);
    }
}
