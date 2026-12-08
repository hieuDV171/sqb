package com.frozenheart.backend.modules.search.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.modules.search.document.UserSearchDoc;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserDirectorySearch {
    public static final String FOLDED_NAME_FIELD = "full_name_folded";
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private final ElasticsearchClient client;

    public record Match(long userId, double score) {}

    public List<Match> search(String keyword, Match after, int size) {
        String folded = foldName(keyword);
        Query query = Query.of(q -> q.bool(b -> b
                .should(s -> s.term(t -> t.field("student_lecturer_code").value(keyword).boost(30f)))
                .should(s -> s.matchPhrase(m -> m.field("full_name").query(keyword).boost(12f)))
                .should(s -> s.matchPhrase(m -> m.field(FOLDED_NAME_FIELD).query(folded).boost(8f)))
                .should(s -> s.matchBoolPrefix(m -> m.field(FOLDED_NAME_FIELD).query(folded).operator(Operator.And).boost(4f)))
                .should(s -> s.match(m -> m.field(FOLDED_NAME_FIELD).query(folded).operator(Operator.And).fuzziness("AUTO")))
                .should(s -> s.matchBoolPrefix(m -> m.field("full_name").query(keyword).operator(Operator.And)))
                .should(s -> s.match(m -> m.field("full_name").query(keyword).operator(Operator.And).fuzziness("AUTO").boost(0.5f)))
                .minimumShouldMatch("1")));
        try {
            return client.search(s -> {
                s.index(UserSearchDoc.INDEX_NAME).query(query).size(size)
                        .source(source -> source.fetch(false)).trackTotalHits(total -> total.enabled(false))
                        .sort(sort -> sort.score(score -> score.order(SortOrder.Desc)))
                        .sort(sort -> sort.field(field -> field.field("id").order(SortOrder.Asc)));
                if (after != null) {
                    s.searchAfter(FieldValue.of(after.score()), FieldValue.of(after.userId()));
                }
                return s;
            }, Void.class).hits().hits().stream()
                    .map(hit -> {
                        FieldValue score = hit.sort().getFirst();
                        return new Match(hit.sort().get(1).longValue(), score.isLong() ? score.longValue() : score.doubleValue());
                    })
                    .toList();
        } catch (IOException | ElasticsearchException ex) {
            log.warn("Could not search the user index", ex);
            throw new AppException(ResponseCode.UNKNOWN_SYSTEM_ERROR, "Không thể tìm người dùng lúc này");
        }
    }

    public static String foldName(String value) {
        if (value == null) return null;
        return MARKS.matcher(Normalizer.normalize(value, Normalizer.Form.NFD)).replaceAll("")
                .toLowerCase(Locale.ROOT).replace('đ', 'd');
    }

    static Map<String, String> vietnameseBackfillReplacements() {
        Map<String, String> replacements = new LinkedHashMap<>();
        String characters = "ÀÁÂÃÈÉÊÌÍÒÓÔÕÙÚÝàáâãèéêìíòóôõùúýĂăĐđĨĩŨũƠơƯư";
        for (char character : characters.toCharArray()) {
            String value = String.valueOf(character);
            replacements.put(value, foldName(value));
        }
        for (char character = '\u1ea0'; character <= '\u1ef9'; character++) {
            String value = String.valueOf(character);
            replacements.put(value, foldName(value));
        }
        for (char character = '\u0300'; character <= '\u036f'; character++) {
            replacements.put(String.valueOf(character), "");
        }
        return replacements;
    }
}
