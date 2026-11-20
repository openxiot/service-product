package cc.openxiot.product.db.specification;

import static org.junit.jupiter.api.Assertions.*;

import cc.openxiot.product.db.specification.argument.ArgumentDefinitionEntity;
import cc.openxiot.product.db.specification.argument.ArgumentDefinitionEntityCodecProvider;
import com.mongodb.MongoClientSettings;
import java.util.List;
import org.bson.BsonDocument;
import org.bson.BsonDocumentReader;
import org.bson.BsonDocumentWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecRegistries;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.codecs.pojo.PojoCodecProvider;
import org.junit.jupiter.api.Test;

/**
 * 回归：动作/事件参数改为 ArgumentDefinitionEntity 后，旧文档里 in/out/arguments 仍是字符串数组，
 * 若没有兼容 codec，整个规范文档读取会抛出 CodecConfigurationException。
 */
class ArgumentDefinitionEntityCodecTest {

    public static class Holder {
        public List<ArgumentDefinitionEntity> in;

        public Holder() {
        }
    }

    private static CodecRegistry registry() {
        PojoCodecProvider provider = PojoCodecProvider.builder()
                .automatic(true)
                .register(new ArgumentDefinitionEntityCodecProvider())
                .build();
        return CodecRegistries.fromRegistries(
                CodecRegistries.fromProviders(provider),
                MongoClientSettings.getDefaultCodecRegistry());
    }

    @Test
    void shouldDecodeLegacyStringArray() {
        Codec<Holder> codec = registry().get(Holder.class);
        BsonDocument legacy = BsonDocument.parse("{'in': ['temperature']}");

        Holder holder = codec.decode(new BsonDocumentReader(legacy), DecoderContext.builder().build());

        assertNotNull(holder.in);
        assertEquals(1, holder.in.size());
        ArgumentDefinitionEntity arg = holder.in.getFirst();
        assertEquals("temperature", arg.type);
        assertEquals(1, arg.minRepeat);
        assertEquals(1, arg.maxRepeat);
    }

    @Test
    void shouldEncodeAndDecodeDocument() {
        Codec<Holder> codec = registry().get(Holder.class);
        Holder holder = new Holder();
        holder.in = List.of(new ArgumentDefinitionEntity("urn:test-ns:property:register-field:00000000", 1, 255));

        BsonDocument encoded = new BsonDocument();
        codec.encode(new BsonDocumentWriter(encoded), holder, EncoderContext.builder().build());

        BsonDocument first = encoded.getArray("in").get(0).asDocument();
        assertEquals("urn:test-ns:property:register-field:00000000", first.getString("property").getValue());
        assertEquals(1, first.getInt32("minRepeat").getValue());
        assertEquals(255, first.getInt32("maxRepeat").getValue());

        Holder decoded = codec.decode(new BsonDocumentReader(encoded), DecoderContext.builder().build());
        assertEquals("urn:test-ns:property:register-field:00000000", decoded.in.getFirst().type);
        assertEquals(255, decoded.in.getFirst().maxRepeat);
    }
}
