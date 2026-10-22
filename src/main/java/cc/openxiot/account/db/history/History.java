package cc.openxiot.account.db.history;

import io.quarkus.runtime.annotations.RegisterForReflection;
import org.bson.codecs.pojo.annotations.BsonId;
import org.bson.codecs.pojo.annotations.BsonProperty;
import org.bson.types.ObjectId;

import java.util.Date;

@RegisterForReflection
public class History {

    @BsonId
    public ObjectId id;

    @BsonProperty("organizationId")
    public String organizationId;

    @BsonProperty("accountId")
    public String accountId;

    @BsonProperty("accountName")
    public String accountName;

    @BsonProperty("accountEmail")
    public String accountEmail;

    @BsonProperty("operation")
    public String operation;

    @BsonProperty("target")
    public String target;

    @BsonProperty("detail")
    public String detail;

    @BsonProperty("detail2")
    public String detail2;

    @BsonProperty("date")
    public Date date;
}