package cc.openxiot.account.db.developer.organization;

import cc.openxiot.account.db.developer.organization.member.Member;
import cc.openxiot.account.db.developer.organization.member.MemberRole;
import cc.openxiot.common.exception.OxException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 开发者组织仓储（vendor 自 service-account；阻塞 MongoClient）。集合绑定在此，实体不携带存储注解。
 */
@ApplicationScoped
public class DeveloperOrganizationRepository {

    @Inject
    MongoClient mongoClient;

    private MongoCollection<DeveloperOrganization> collection() {
        return mongoClient.getDatabase("account").getCollection("developer-organizations", DeveloperOrganization.class);
    }

    public long count() {
        return collection().countDocuments();
    }

    public DeveloperOrganization findById(String code) {
        return collection().find(Filters.eq("_id", code)).first();
    }

    public List<DeveloperOrganization> findByMember(String accountId) {
        return collection().find(Filters.eq("members.developerId", accountId)).into(new ArrayList<>());
    }

    public void check(String organizationId, String accountId, String role) throws OxException {
        DeveloperOrganization organization = collection().find(Filters.eq("_id", organizationId)).first();
        if (organization == null) {
            throw new OxException("organization not found");
        }

        Map<String, Member> members = organization.members != null
                ? organization.members.stream().collect(Collectors.toMap(Member::developerId, Function.identity()))
                : Map.of();
        Member member = members.get(accountId);
        if (member == null) {
            throw new OxException("accountId not found in organization");
        }

        // 普通成员，但是要求管理员
        if (MemberRole.MEMBER.equals(member.role) && MemberRole.ADMIN.equals(role)) {
            throw new OxException("accountId not admin");
        }
    }
}