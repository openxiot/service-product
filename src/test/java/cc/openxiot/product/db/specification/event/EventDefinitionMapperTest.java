package cc.openxiot.product.db.specification.event;

import static org.junit.jupiter.api.Assertions.*;

import cc.openxiot.product.db.specification.argument.ArgumentDefinitionEntity;
import cc.openxiot.product.db.specification.SpecificationEntity;
import cc.openxiot.product.db.specification.namespace.NamespaceDefinitionEntity;
import cc.openxiot.product.db.specification.property.PropertyDefinitionEntity;
import cn.geekcity.xiot.spec.definition.ArgumentDefinition;
import cn.geekcity.xiot.spec.definition.EventDefinition;
import cn.geekcity.xiot.spec.definition.urn.EventType;
import cn.geekcity.xiot.spec.definition.urn.PropertyType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EventDefinitionMapperTest {

    private static SpecificationEntity createSpec() {
        SpecificationEntity spec = new SpecificationEntity();
        spec.namespace = new NamespaceDefinitionEntity();
        spec.namespace.code = "test-ns";
        spec.properties = new HashMap<>();
        PropertyDefinitionEntity prop = new PropertyDefinitionEntity();
        prop.code = "temperature";
        prop.value = 0;
        spec.properties.put("temperature", prop);
        return spec;
    }

    @Test
    void shouldMapDefinitionToEntity() {
        EventType type = new EventType("test-ns", "overheat", 1);
        EventDefinition def = new EventDefinition(type, Map.of("en", "Overheat"), java.util.List.of());
        def.lifecycle("development");

        EventDefinitionEntity entity = EventDefinitionMapper.toEntity(def);

        assertNotNull(entity);
        assertEquals("overheat", entity.code);
        assertEquals(1, entity.value);
        assertEquals(Map.of("en", "Overheat"), entity.description);
        assertEquals("development", entity.lifecycle);
    }

    @Test
    void shouldMapEntityToDefinition() {
        SpecificationEntity spec = createSpec();
        EventDefinitionEntity entity = new EventDefinitionEntity();
        entity.code = "alarm";
        entity.value = 2;
        entity.description = Map.of("en", "Alarm");
        entity.arguments = List.of(new ArgumentDefinitionEntity("temperature"));
        entity.lifecycle = "released";

        EventDefinition def = EventDefinitionMapper.toDefinition(spec, entity);

        assertNotNull(def);
        assertEquals("test-ns", def.type().ns());
        assertEquals("alarm", def.type().name());
        assertEquals(2, def.type().value());
        assertEquals(Map.of("en", "Alarm"), def.description());
        assertEquals(1, def.arguments().size());
        assertEquals("temperature", def.arguments().getFirst().type().name());
        assertEquals("released", def.lifecycle().toString());
    }

    @Test
    void shouldHandleNullArguments() {
        SpecificationEntity spec = createSpec();
        EventDefinitionEntity entity = new EventDefinitionEntity();
        entity.code = "simple-event";
        entity.value = 0;
        entity.description = Map.of("en", "Simple");
        entity.arguments = null;
        entity.lifecycle = "development";

        EventDefinition def = EventDefinitionMapper.toDefinition(spec, entity);

        assertNotNull(def);
        assertTrue(def.arguments().isEmpty());
    }

    @Test
    void shouldRoundTrip() {
        EventType type = new EventType("test-ns", "motion", 3);
        // 回归：历史实体只存参数属性名，repeat 丢失；(1,255) 读回时会变成默认的 [1,1]。
        EventDefinition original = new EventDefinition(type, Map.of("en", "Motion Detected"), List.of(
                new ArgumentDefinition(new PropertyType("test-ns", "temperature", 0)),
                new ArgumentDefinition(new PropertyType("test-ns", "samples", 0), 1, 255)
        ));
        original.lifecycle("preview");

        EventDefinitionEntity entity = EventDefinitionMapper.toEntity(original);
        SpecificationEntity spec = createSpec();
        EventDefinition result = EventDefinitionMapper.toDefinition(spec, entity);

        assertEquals(original.type().ns(), result.type().ns());
        assertEquals(original.type().name(), result.type().name());
        assertEquals(original.type().value(), result.type().value());
        assertEquals(original.description(), result.description());
        assertEquals(original.lifecycle().toString(), result.lifecycle().toString());
        assertEquals(2, result.arguments().size());
        assertEquals(1, result.arguments().get(1).minRepeat());
        assertEquals(255, result.arguments().get(1).maxRepeat());
    }

    @Test
    void shouldFallbackToLegacyNamesWithoutJson() {
        // 历史数据由 ArgumentDefinitionEntityCodec 解码为仅含属性名、repeat 默认 [1,1]
        SpecificationEntity spec = createSpec();
        EventDefinitionEntity entity = new EventDefinitionEntity();
        entity.code = "legacy-event";
        entity.value = 4;
        entity.description = Map.of("en", "Legacy");
        entity.arguments = List.of(new ArgumentDefinitionEntity("temperature"));
        entity.lifecycle = "development";

        EventDefinition def = EventDefinitionMapper.toDefinition(spec, entity);

        assertNotNull(def);
        assertEquals(1, def.arguments().size());
        assertEquals("temperature", def.arguments().getFirst().type().name());
        assertEquals(1, def.arguments().getFirst().minRepeat());
        assertEquals(1, def.arguments().getFirst().maxRepeat());
    }

    @Test
    void shouldReturnNullForNullInput() {
        assertNull(EventDefinitionMapper.toEntity(null));
        assertNull(EventDefinitionMapper.toDefinition(new SpecificationEntity(), null));
    }
}
