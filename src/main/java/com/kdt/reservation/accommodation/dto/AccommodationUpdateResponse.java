package com.kdt.reservation.accommodation.dto;

import com.kdt.reservation.accommodation.Accommodation;
import com.kdt.reservation.accommodation.Type;
import com.kdt.reservation.accommodation.dto.AccommodationDetailResponse.FeatureInfo;

import java.time.LocalDateTime;
import java.util.List;

// 숙소 수정 응답 (명세 7.3). 필드 뜻은 숙소 상세(6.2)와 같다.
public record AccommodationUpdateResponse(
        Long accommodationId,
        String name,
        String description,
        Type type,
        String region,
        String address,
        String addressDetail,
        List<String> imageUrls,
        List<FeatureInfo> features,
        LocalDateTime updatedAt
) {

    public static AccommodationUpdateResponse of(Accommodation accommodation, List<String> imageUrls,
                                                 List<FeatureInfo> features) {
        return new AccommodationUpdateResponse(
                accommodation.getId(),
                accommodation.getName(),
                accommodation.getDescription(),
                accommodation.getType(),
                accommodation.getRegion(),
                accommodation.getAddress(),
                accommodation.getAddress_detail(),
                imageUrls,
                features,
                accommodation.getUpdated_at()
        );
    }
}
