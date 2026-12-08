package com.frozenheart.backend.modules.gamification.service.impl;

import com.jayway.jsonpath.JsonPath;
import com.frozenheart.backend.core.constant.ResponseCode;
import com.frozenheart.backend.core.dto.jwt.JwtPayload;
import com.frozenheart.backend.core.entity.session.Semester;
import com.frozenheart.backend.core.exception.AppException;
import com.frozenheart.backend.core.util.AnonymizerUtil;
import com.frozenheart.backend.core.util.RedisKeyUtil;
import com.frozenheart.backend.modules.gamification.controller.GamificationController;
import com.frozenheart.backend.modules.gamification.dto.LeaderboardPeriod;
import com.frozenheart.backend.modules.search.service.UserDirectorySearch;
import com.frozenheart.backend.modules.session.service.CurrentSemesterService;
import com.frozenheart.backend.modules.user.repository.UserProfileRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.DefaultTypedTuple;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class GamificationLeaderboardTest {
    private static final String SEMESTER_KEY = RedisKeyUtil.buildLeaderboardKey(LeaderboardPeriod.SEMESTER, 12L, null);
    private static final String SUBJECT_KEY = RedisKeyUtil.buildLeaderboardKey(LeaderboardPeriod.SUBJECT, 12L, 19L);

    @Mock private CurrentSemesterService currentSemesterService;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ZSetOperations<String, String> sortedSet;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private UserDirectorySearch userDirectorySearch;
    @Mock private AnonymizerUtil anonymizerUtil;
    @InjectMocks private GamificationServiceImpl service;

    @BeforeEach
    void setContext() {
        var authentication = new UsernamePasswordAuthenticationToken("7", null, List.of());
        authentication.setDetails(JwtPayload.builder().userId(7L).build());
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @CsvSource({"20,0", "21,20", "27,20", "40,20", "41,40"})
    void findsThePageOfTheCurrentRankAndCapsItAtTwenty(int rank, long start) {
        when(currentSemesterService.findCurrentSemester()).thenReturn(Semester.builder().id(12L).build());
        when(redisTemplate.opsForZSet()).thenReturn(sortedSet);
        when(sortedSet.zCard(SEMESTER_KEY)).thenReturn(80L);
        when(sortedSet.reverseRank(eq(SEMESTER_KEY), anyString()))
                .thenAnswer(invocation -> "700".equals(invocation.getArgument(1)) ? rank - 1L : null);
        Set<ZSetOperations.TypedTuple<String>> rows = new LinkedHashSet<>();
        LongStream.rangeClosed(start + 1, start + 20).forEach(row -> rows.add(
                new DefaultTypedTuple<>(row == rank ? "700" : Long.toString(row), 2000d)));
        when(sortedSet.reverseRangeWithScores(SEMESTER_KEY, start, start + 19)).thenReturn(rows);

        var response = service.getLeaderboard(LeaderboardPeriod.SEMESTER, null, null, null, 50, 700L);

        assertEquals(20, response.entries().size());
        assertEquals(start + 1, response.entries().getFirst().rank());
        assertEquals(rank, response.entries().stream().filter(entry -> entry.userId() == 700L).findFirst().orElseThrow().rank());
        assertEquals(start + 20, response.pagination().after());
        verify(userProfileRepository).findAllById(any());
    }

    @Test
    void missingAnchorInTheSelectedSubjectReturnsNotFound() {
        when(currentSemesterService.findCurrentSemester()).thenReturn(Semester.builder().id(12L).build());
        when(redisTemplate.opsForZSet()).thenReturn(sortedSet);
        when(sortedSet.zCard(SUBJECT_KEY)).thenReturn(20L);
        when(sortedSet.reverseRank(eq(SUBJECT_KEY), anyString())).thenReturn(null);

        var error = assertThrows(AppException.class,
                () -> service.getLeaderboard(LeaderboardPeriod.SUBJECT, 19L, null, null, 20, 700L));

        assertEquals(ResponseCode.RESOURCE_NOT_FOUND, error.getResponseCode());
        verify(sortedSet, never()).reverseRangeWithScores(any(), anyLong(), anyLong());
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchSkipsPeopleOutsideTheBoardAndKeepsRankFromRedis() {
        when(currentSemesterService.findCurrentSemester()).thenReturn(Semester.builder().id(12L).build());
        when(redisTemplate.hasKey(SUBJECT_KEY)).thenReturn(true);
        when(userDirectorySearch.search("hong nh", null, 80)).thenReturn(List.of(
                new UserDirectorySearch.Match(40, 11), new UserDirectorySearch.Match(70, 10)));
        when(redisTemplate.executePipelined(any(RedisCallback.class))).thenReturn(Arrays.asList(null, null, 26L, 1800d));

        var response = service.searchLeaderboard(LeaderboardPeriod.SUBJECT, 19L, "hong nh", null);

        assertEquals(1, response.entries().size());
        assertEquals(70L, response.entries().getFirst().userId());
        assertEquals(27, response.entries().getFirst().rank());
        assertEquals(18d, response.entries().getFirst().totalPoints());
        assertNull(response.after());
        verify(userProfileRepository).findAllById(List.of(70L));
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchContinuesAfterTheLastConsumedCandidateAndKeepsTheEleventhMatch() throws Exception {
        when(currentSemesterService.findCurrentSemester()).thenReturn(Semester.builder().id(12L).build());
        when(redisTemplate.hasKey(SUBJECT_KEY)).thenReturn(true);
        var candidates = LongStream.rangeClosed(1, 12)
                .mapToObj(id -> new UserDirectorySearch.Match(id, 10)).toList();
        List<Object> ranksAndScores = new ArrayList<>();
        for (long id = 1; id <= 12; id++) {
            ranksAndScores.add(id == 11 ? null : id + 19);
            ranksAndScores.add(id == 11 ? null : 1800d);
        }
        when(userDirectorySearch.search("nguyen minh", null, 80)).thenReturn(candidates);
        when(userDirectorySearch.search("nguyen minh", candidates.get(10), 80)).thenReturn(List.of(candidates.getLast()));
        when(redisTemplate.executePipelined(any(RedisCallback.class)))
                .thenReturn(ranksAndScores).thenReturn(List.of(31L, 1800d));

        var mvc = MockMvcBuilders.standaloneSetup(new GamificationController(service)).build();
        String endpoint = "/games/leaderboard/search";
        var first = mvc.perform(get(endpoint).param("period", "SUBJECT").param("subject_id", "19")
                        .param("q", "nguyen minh"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries[*].rank").value(equalTo(IntStream.rangeClosed(21, 30).boxed().toList())))
                .andExpect(jsonPath("$.data.after").isNotEmpty())
                .andReturn();

        String after = JsonPath.read(first.getResponse().getContentAsString(), "$.data.after");
        mvc.perform(get(endpoint).param("period", "SUBJECT").param("subject_id", "19")
                        .param("q", "nguyen minh").param("after", after))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries[*].rank").value(equalTo(List.of(32))))
                .andExpect(jsonPath("$.data.after").doesNotExist());
    }

    @Test
    void foldsComposedAndDecomposedVietnameseNames() {
        assertEquals("do hong nhan", UserDirectorySearch.foldName("Đỗ Hồng Nhân"));
        assertEquals("do hong nhan", UserDirectorySearch.foldName("Đo\u0302\u0303 Ho\u0302\u0300ng Nha\u0302n"));
    }
}
