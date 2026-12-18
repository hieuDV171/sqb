package com.frozenheart.backend.modules.search.service;

import java.util.List;

public interface UserDirectory {
    List<Match> search(String keyword, Match after, int size);

    record Match(long userId, double score) {}
}
