package com.frozenheart.backend.persistence.session;

public interface RatingAverageProjection {
    Double getAvgRating();

    Long getTotalRatings();
}
