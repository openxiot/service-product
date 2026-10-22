package cc.openxiot.product.db.specification;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class SpecificationRepository {

    @Inject
    MongoClient mongoClient;

    private MongoCollection<SpecificationEntity> collection() {
        return mongoClient.getDatabase("product").getCollection("specifications", SpecificationEntity.class);
    }

    public Optional<SpecificationEntity> findOptionalByNamespace(String namespace) {
        return Optional.ofNullable(collection().find(Filters.eq("namespace.code", namespace)).first());
    }

    public SpecificationEntity findByNamespace(String namespace) {
        SpecificationEntity entity = findOptionalByNamespace(namespace).orElse(null);
        if (entity != null) {
            if (entity.actions == null) {
                entity.actions = new HashMap<>();
            }

            if (entity.devices == null) {
                entity.devices = new HashMap<>();
            }

            if (entity.events == null) {
                entity.events = new HashMap<>();
            }

            if (entity.formats == null) {
                entity.formats = new HashMap<>();
            }

            if (entity.properties == null) {
                entity.properties = new HashMap<>();
            }

            if (entity.services == null) {
                entity.services = new HashMap<>();
            }

            if (entity.units == null) {
                entity.units = new HashMap<>();
            }
        }

        return entity;
    }

    public List<SpecificationEntity> findByOrganization(String organization) {
        return collection().find(Filters.eq("namespace.organization", organization)).into(new ArrayList<>());
    }

    public List<SpecificationEntity> listAll() {
        return collection().find().into(new ArrayList<>());
    }

    public long count() {
        return collection().countDocuments();
    }

    public SpecificationEntity findById(ObjectId id) {
        return collection().find(Filters.eq("_id", id)).first();
    }

    public SpecificationEntity insert(SpecificationEntity entity) {
        if (entity.id == null) {
            entity.id = new ObjectId();
        }
        collection().insertOne(entity);
        return entity;
    }

    public SpecificationEntity update(SpecificationEntity entity) {
        collection().replaceOne(Filters.eq("_id", entity.id), entity);
        return entity;
    }

    public void delete(SpecificationEntity entity) {
        collection().deleteOne(Filters.eq("_id", entity.id));
    }
}