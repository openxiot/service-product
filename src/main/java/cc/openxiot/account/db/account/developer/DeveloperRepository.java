package cc.openxiot.account.db.account.developer;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.bson.types.ObjectId;

@ApplicationScoped
public class DeveloperRepository {

    @Inject
    MongoClient mongoClient;

    private MongoCollection<Developer> collection() {
        return mongoClient.getDatabase("account").getCollection("account-developers", Developer.class);
    }

    public Developer findById(ObjectId id) {
        return collection().find(Filters.eq("_id", id)).first();
    }
}