package cc.openxiot.product.db.product;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.Optional;

@ApplicationScoped
public class ProductRepository {

    @Inject
    MongoClient mongoClient;

    private MongoCollection<ProductEntity> collection() {
        return mongoClient.getDatabase("product").getCollection("products", ProductEntity.class);
    }

    public ProductEntity findById(ObjectId id) {
        return collection().find(Filters.eq("_id", id)).first();
    }

    public java.util.List<ProductEntity> findByOrg(String organizationId) {
        return collection().find(Filters.eq("basic.organization", organizationId)).into(new ArrayList<>());
    }

    public ProductEntity findByOrgAndModel(String organizationId, String model) {
        return collection()
                .find(Filters.and(Filters.eq("basic.organization", organizationId), Filters.eq("basic.model", model)))
                .first();
    }

    public Optional<ProductEntity> findOptionalByOrgAndModel(String organizationId, String model) {
        return Optional.ofNullable(findByOrgAndModel(organizationId, model));
    }

    public ProductEntity findByUploadToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return collection().find(Filters.eq("firmwareUploadTokens.token", token)).first();
    }

    public java.util.List<ProductEntity> listAll() {
        return collection().find().into(new ArrayList<>());
    }

    public long count() {
        return collection().countDocuments();
    }

    public ProductEntity insert(ProductEntity product) {
        if (product.id == null) {
            product.id = new ObjectId();
        }
        collection().insertOne(product);
        return product;
    }

    /** 全量替换一条（{@code product.id} 必须是已存在的落库主键）。 */
    public ProductEntity update(ProductEntity product) {
        if (product.id == null) {
            throw new IllegalArgumentException("product id is required for update");
        }
        collection().replaceOne(Filters.eq("_id", product.id), product);
        return product;
    }

    public void delete(ObjectId id) {
        collection().deleteOne(Filters.eq("_id", id));
    }
}