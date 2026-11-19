package cc.openxiot.product.db.product.manual;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import cc.openxiot.common.person.Person;
import cn.geekcity.xiot.spec.lifecycle.Lifecycle;
import cn.geekcity.xiot.spec.product.manual.ProductManual;
import java.util.Date;
import org.junit.jupiter.api.Test;

class ProductManualMapperTest {

    private static ProductManual manual() {
        return new ProductManual()
                .pages(List.of(
                        new ProductManual.Page().index(1).url("https://cdn/manual1.pdf"),
                        new ProductManual.Page().index(2).url("https://cdn/manual2.pdf")))
                .lifecycle(Lifecycle.DEVELOPMENT);
    }

    private static ProductManualEntity entity() {
        ProductManualEntity entity = new ProductManualEntity();
        entity.pages = new ArrayList<>();
        ProductManualPageEntity p1 = new ProductManualPageEntity();
        p1.index = 1;
        p1.url = "https://cdn/manual1.pdf";
        entity.pages.add(p1);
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
    void shouldMapManualToEntity() {
        ProductManualEntity mapped = ProductManualMapper.toEntity(manual());

        assertNotNull(mapped);
        assertEquals(2, mapped.pages.size());
        assertEquals(1, mapped.pages.get(0).index);
        assertEquals("https://cdn/manual1.pdf", mapped.pages.get(0).url);
        assertEquals("development", mapped.lifecycle);
    }

    @Test
    void shouldMapEntityToManual() {
        ProductManual manual = ProductManualMapper.toManual(entity());

        assertNotNull(manual);
        assertEquals(1, manual.pages().size());
        assertEquals("https://cdn/manual1.pdf", manual.pages().get(0).url());
        assertEquals("development", manual.lifecycle().toString());
        assertEquals("creator-1", manual.creator().id());
        assertEquals("updater-1", manual.updater().id());
    }

    @Test
    void shouldRoundTrip() {
        ProductManualEntity entity = ProductManualMapper.toEntity(manual());
        ProductManual back = ProductManualMapper.toManual(entity);

        assertEquals(2, back.pages().size());
        assertEquals(2, back.pages().get(1).index());
        assertEquals("https://cdn/manual2.pdf", back.pages().get(1).url());
        assertEquals("development", back.lifecycle().toString());
    }

    @Test
    void shouldReturnNullForNullEntity() {
        assertNull(ProductManualMapper.toManual(null));
        assertNull(ProductManualMapper.toEntity(null));
    }

    @Test
    void shouldDefaultMissingLifecycleToDevelopment() {
        ProductManualEntity entity = entity();
        entity.lifecycle = null;

        assertEquals("development", ProductManualMapper.toManual(entity).lifecycle().toString());
    }

    @Test
    void emptyShouldReturnDevelopmentPages() {
        ProductManual empty = ProductManualMapper.empty();

        assertNotNull(empty.pages());
        assertTrue(empty.pages().isEmpty());
        assertEquals("development", empty.lifecycle().toString());
    }
}