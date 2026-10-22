package cc.openxiot.product.db.template;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class TemplateRepository {

    @Inject
    MongoClient mongoClient;

    private MongoCollection<TemplateEntity> collection() {
        return mongoClient.getDatabase("product").getCollection("templates", TemplateEntity.class);
    }

    public List<TemplateEntity> findByOrganization(String organization) {
        return collection().find(Filters.eq("organization", organization)).into(new ArrayList<>());
    }

    public List<TemplateEntity> findByNamespace(String namespace) {
        return collection().find(Filters.eq("ns", namespace)).into(new ArrayList<>());
    }

    public List<TemplateSummaryEntity> getSummaryByOrganization(String organization) {
        return collection()
                .find(Filters.eq("organization", organization), TemplateSummaryEntity.class)
                .into(new ArrayList<>());
    }

    public List<TemplateSummaryEntity> getSummaryByNamespace(String namespace) {
        return collection()
                .find(Filters.eq("ns", namespace), TemplateSummaryEntity.class)
                .into(new ArrayList<>());
    }

    public List<TemplateSummaryEntity> getAllSummary() {
        return collection().find(TemplateSummaryEntity.class).into(new ArrayList<>());
    }

    public TemplateEntity findBy(String namespace, String organization, String model, int version) {
        List<org.bson.conversions.Bson> fs = new ArrayList<>();
        if (namespace != null) {
            fs.add(Filters.eq("ns", namespace));
        }
        if (organization != null) {
            fs.add(Filters.eq("organization", organization));
        }
        if (model != null) {
            fs.add(Filters.eq("model", model));
        }
        fs.add(Filters.eq("version", version));

        return collection().find(Filters.and(fs)).first();
    }

    public long count() {
        return collection().countDocuments();
    }

    public TemplateEntity findById(String type) {
        return collection().find(Filters.eq("_id", type)).first();
    }

    public TemplateEntity insert(TemplateEntity entity) {
        collection().insertOne(entity);
        return entity;
    }

    public TemplateEntity update(TemplateEntity entity) {
        collection().replaceOne(Filters.eq("_id", entity.type), entity);
        return entity;
    }

    public void delete(TemplateEntity entity) {
        collection().deleteOne(Filters.eq("_id", entity.type));
    }
}