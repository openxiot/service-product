package cc.openxiot.product.db.product.manual;

import cc.openxiot.common.person.PersonConvertor;
import cn.geekcity.xiot.spec.lifecycle.Lifecycle;
import cn.geekcity.xiot.spec.product.manual.ProductManual;

import java.util.ArrayList;
import java.util.List;

public class ProductManualMapper {

    public static ProductManualEntity toEntity(ProductManual manual) {
        if (manual == null) {
            return null;
        }

        ProductManualEntity entity = new ProductManualEntity();
        entity.pages = toPageEntities(manual.pages());
        entity.lifecycle = normalize(manual.lifecycle());
        entity.creator = PersonConvertor.of(manual.creator());
        entity.updater = PersonConvertor.of(manual.updater());
        return entity;
    }

    public static ProductManual toManual(ProductManualEntity entity) {
        if (entity == null) {
            return null;
        }

        ProductManual manual = new ProductManual()
                .pages(toPages(entity.pages))
                .lifecycle(normalize(entity.lifecycle));

        if (entity.creator != null && entity.creator.timestamp != null) {
            manual.creator(PersonConvertor.toCreator(entity.creator));
        }

        manual.updater(PersonConvertor.toUpdater(entity.updater));

        return manual;
    }

    // 空说明书默认 development，避免 Client 拿到 undefined
    public static ProductManual empty() {
        return new ProductManual()
                .pages(new ArrayList<>())
                .lifecycle(Lifecycle.DEVELOPMENT);
    }

    private static List<ProductManualPageEntity> toPageEntities(List<ProductManual.Page> pages) {
        List<ProductManualPageEntity> list = new ArrayList<>();

        if (pages != null) {
            for (ProductManual.Page page : pages) {
                ProductManualPageEntity entity = new ProductManualPageEntity();
                entity.index = page.index();
                entity.url = page.url();
                list.add(entity);
            }
        }

        return list;
    }

    private static List<ProductManual.Page> toPages(List<ProductManualPageEntity> pages) {
        List<ProductManual.Page> list = new ArrayList<>();

        if (pages != null) {
            for (ProductManualPageEntity page : pages) {
                list.add(new ProductManual.Page()
                        .index(page.index)
                        .url(page.url));
            }
        }

        return list;
    }

    private static String normalize(Lifecycle lifecycle) {
        Lifecycle value = lifecycle == null || lifecycle == Lifecycle.UNDEFINED ? Lifecycle.DEVELOPMENT : lifecycle;
        return value.toString();
    }

    private static String normalize(String lifecycle) {
        return normalize(Lifecycle.of(lifecycle));
    }
}