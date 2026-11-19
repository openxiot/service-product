package cc.openxiot.product.db.product.wizard;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import cc.openxiot.common.person.Person;
import cn.geekcity.xiot.spec.lifecycle.Lifecycle;
import cn.geekcity.xiot.spec.product.wizard.ProductWizard;
import java.util.Date;
import org.junit.jupiter.api.Test;

class ProductWizardMapperTest {

    private static ProductWizard wizard() {
        return new ProductWizard()
                .steps(List.of(
                        new ProductWizard.Step().index(1).image("https://cdn/img1.png").description("开机"),
                        new ProductWizard.Step().index(2).image("https://cdn/img2.png").description("配网")))
                .lifecycle(Lifecycle.DEVELOPMENT);
    }

    private static ProductWizardEntity entity() {
        ProductWizardEntity entity = new ProductWizardEntity();
        entity.steps = new ArrayList<>();
        ProductWizardStepEntity s1 = new ProductWizardStepEntity();
        s1.index = 1;
        s1.image = "https://cdn/img1.png";
        s1.description = "开机";
        entity.steps.add(s1);
        entity.lifecycle = "development";
        entity.creator = new Person();
        entity.creator.id = "creator-1";
        entity.creator.name = "Alice";
        entity.creator.timestamp = new Date(1000L);
        entity.updater = new Person();
        entity.updater.id = "updater-1";
        entity.updater.name = "Bob";
        entity.updater.timestamp = new Date(2000L);
        return entity;
    }

    @Test
    void shouldMapWizardToEntity() {
        ProductWizardEntity mapped = ProductWizardMapper.toEntity(wizard());

        assertNotNull(mapped);
        assertEquals(2, mapped.steps.size());
        assertEquals(1, mapped.steps.get(0).index);
        assertEquals("开机", mapped.steps.get(0).description);
        assertEquals("development", mapped.lifecycle);
    }

    @Test
    void shouldMapEntityToWizard() {
        ProductWizard wizard = ProductWizardMapper.toWizard(entity());

        assertNotNull(wizard);
        assertEquals(1, wizard.steps().size());
        assertEquals(1, wizard.steps().get(0).index());
        assertEquals("https://cdn/img1.png", wizard.steps().get(0).image());
        assertEquals("development", wizard.lifecycle().toString());
        assertEquals("creator-1", wizard.creator().id());
        assertEquals("updater-1", wizard.updater().id());
    }

    @Test
    void shouldRoundTrip() {
        ProductWizard wizard = productWizardBack(ProductWizardMapper.toWizard(ProductWizardMapper.toEntity(wizard())));

        assertEquals(2, wizard.steps().size());
        assertEquals("development", wizard.lifecycle().toString());
        assertEquals(2, wizard.steps().get(1).index());
        assertEquals("配网", wizard.steps().get(1).description());
    }

    @Test
    void shouldReturnNullForNullEntity() {
        assertNull(ProductWizardMapper.toWizard(null));
        assertNull(ProductWizardMapper.toEntity(null));
    }

    @Test
    void shouldDefaultMissingLifecycleToDevelopment() {
        ProductWizardEntity entity = entity();
        entity.lifecycle = null;

        assertEquals("development", ProductWizardMapper.toWizard(entity).lifecycle().toString());
    }

    @Test
    void emptyShouldReturnDevelopmentSteps() {
        ProductWizard empty = ProductWizardMapper.empty();

        assertNotNull(empty.steps());
        assertTrue(empty.steps().isEmpty());
        assertEquals("development", empty.lifecycle().toString());
    }

    private static ProductWizard productWizardBack(ProductWizard wizard) {
        ProductWizardEntity entity = ProductWizardMapper.toEntity(wizard);
        return ProductWizardMapper.toWizard(entity);
    }
}