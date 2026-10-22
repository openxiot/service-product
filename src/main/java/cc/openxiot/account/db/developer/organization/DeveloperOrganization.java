package cc.openxiot.account.db.developer.organization;

import cc.openxiot.account.db.developer.organization.member.Member;
import cc.openxiot.common.person.Person;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.bson.codecs.pojo.annotations.BsonId;
import org.bson.codecs.pojo.annotations.BsonProperty;

import java.util.List;

@RegisterForReflection
public class DeveloperOrganization {

    @BsonId
    public String code;

    @BsonProperty("name")
    public String name;

    @BsonProperty("creator")
    public Person creator;

    @BsonProperty("members")
    public List<Member> members;
}