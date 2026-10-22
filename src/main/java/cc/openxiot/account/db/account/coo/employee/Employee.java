package cc.openxiot.account.db.account.coo.employee;

import io.quarkus.runtime.annotations.RegisterForReflection;
import org.bson.codecs.pojo.annotations.BsonId;
import org.bson.codecs.pojo.annotations.BsonProperty;
import org.bson.types.ObjectId;

@RegisterForReflection
public class Employee {

    @BsonId
    public ObjectId id;

    @BsonProperty("avatar")
    public String avatar;

    @BsonProperty("email")
    public String email;

    @BsonProperty("username")
    public String username;

    @BsonProperty("platformId")
    public String platformId;

    @BsonProperty("platformAccountId")
    public String platformAccountId;
}