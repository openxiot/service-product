package cc.openxiot.account.db.history;

import cc.openxiot.account.db.account.developer.Developer;
import cc.openxiot.account.db.account.developer.DeveloperRepository;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.json.JsonObject;
import org.bson.types.ObjectId;

import java.util.Date;

/**
 * 操作历史仓储（vendor 自 service-account；阻塞 MongoClient）。集合绑定在此，{@link History} 不携带存储注解。
 */
@ApplicationScoped
public class HistoryRepository {

    @Inject
    MongoClient mongoClient;

    @Inject
    DeveloperRepository developerRepository;

    private MongoCollection<History> collection() {
        return mongoClient.getDatabase("account").getCollection("account-histories", History.class);
    }

    // ---------------------------------------------------------------------------
    // 开发者日志（product 侧只用到 addDeveloper）
    // ---------------------------------------------------------------------------

    public void addDeveloper(String organizationId, String developerId, String operation, String target, JsonObject detail) {
        addDeveloper(organizationId, developerId, operation, target, detail.toString());
    }

    public void addDeveloper(String organizationId, String developerId, String operation, String target, String detail) {
        addDeveloper(organizationId, developerId, operation, target, detail, "{}");
    }

    public void addDeveloper(String organizationId, String developerId, String operation, String target, String detail, String detail2) {
        Developer developer = developerRepository.findById(new ObjectId(developerId));
        if (developer != null) {
            History history = new History();
            history.organizationId = organizationId;
            history.accountId = developerId;
            history.accountName = developer.username;
            history.accountEmail = developer.email;
            history.operation = operation;
            history.target = target;
            history.detail = detail;
            history.detail2 = detail2;
            history.date = new Date();
            insert(history);
        }
    }

    private void insert(History history) {
        if (history.id == null) {
            history.id = new ObjectId();
        }
        collection().insertOne(history);
    }
}