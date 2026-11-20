package cc.openxiot.product.db.specification.event;

import cc.openxiot.product.db.specification.argument.ArgumentDefinitionEntity;
import io.quarkus.runtime.annotations.RegisterForReflection;

import java.util.List;
import java.util.Map;

@RegisterForReflection
public class EventDefinitionEntity {

    public String lifecycle;

    public String code;

    public int value;

    public Map<String, String> description;

    public List<ArgumentDefinitionEntity> arguments;
}
