package com.kdt.reservation.accommodation;

import com.kdt.reservation.accommodation.dto.*;
import com.kdt.reservation.accommodation.dto.AccommodationDetailResponse.FeatureInfo;
import com.kdt.reservation.accommodation.dto.AccommodationDetailResponse.RoomInfo;
import com.kdt.reservation.common.Feature;
import com.kdt.reservation.common.FeatureTarget;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.common.response.ApiResponse;
import com.kdt.reservation.feature.FeatureRepository;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationRepository;
import com.kdt.reservation.reservation.Status;
import com.kdt.reservation.review.ReviewService;
import com.kdt.reservation.review.ReviewSummary;
import com.kdt.reservation.room.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AccommodationService {
    private final AccommodationRepository accommodationRepository;

    // 아래는 숙소 상세 조회(#27)를 위해 추가한 것들이다.
    // - final: 한 번 넣어 주면 바뀌지 않는다는 뜻. 실수로 다른 것으로 바꿔치기하는 일을 막는다.
    // - 값은 스프링이 생성자를 통해 알아서 넣어 준다. (이것을 "의존성 주입"이라고 한다)
    //   그래서 new AccommodationImageRepository() 같은 코드를 직접 쓰지 않는다.
    private final AccommodationImageRepository accommodationImageRepository;
    private final AccommodationFeatureRepository accommodationFeatureRepository;
    // 숙소 상세에는 객실 정보도 들어가므로 객실 쪽 레포지토리도 넘겨받아 쓴다.
    private final RoomRepository roomRepository;
    private final RoomImageRepository roomImageRepository;
    private final RoomFeatureRepository roomFeatureRepository;
    // 리뷰 수와 평균 평점은 리뷰 담당(D)이 만든 리뷰 서비스에 물어본다. (PR #50)
    // 이유: 리뷰를 세고 평균을 내는 규칙(삭제된 리뷰 제외, 소수 첫째 자리 반올림, 리뷰가 없으면 0)을
    //       리뷰 쪽 한 곳에만 두면, 숙소 상세·숙소 목록·리뷰 목록의 숫자가 항상 서로 같게 나온다.
    private final ReviewService reviewService;

    // 아래는 숙소 목록 조회(#36)를 위해 추가한 것들이다.
    private final AccommodationSearchRepository accommodationSearchRepository;
    private final FeatureRepository featureRepository;

    // 날짜 조건에서 "예약이 잡혀 있다"고 보는 예약 상태 (명세 6.1)
    private static final List<Status> ACTIVE_RESERVATION_STATUSES = List.of(Status.PENDING, Status.CONFIRMED);
    // 편의시설 조건이 없을 때 조회문의 in (...) 자리에 넣는 값. 빈 목록은 넣을 수 없어서 쓰는 자리 채움이다.
    private static final List<Long> NO_FEATURE_IDS = List.of(-1L);

    private final ReservationRepository reservationRepository;
    private final Clock clock;

    /**
     * 숙소 상세 조회. (명세 6.2, 이슈 #27)
     *
     * [이 메서드가 서비스에 있는 이유] 요청은 Controller -> Service -> Repository -> DB 순서로 흘러간다.
     * - Controller : 주소(URL)와 연결되는 입구. 요청을 받고 응답 모양으로 감싸서 돌려준다.
     * - Service    : 규칙을 처리한다. (없으면 에러, 삭제된 숙소는 제외 등)  <- 이 메서드
     * - Repository : DB 에서 꺼내고 저장한다.
     * 이렇게 나누면 "규칙을 고칠 때는 Service 만" 보면 되어 찾기 쉽다.
     *
     * [@Transactional(readOnly = true) 를 붙인 이유]
     * - @Transactional : 이 메서드가 끝날 때까지 DB 연결을 하나로 묶어 유지한다.
     *     우리 프로젝트는 open-in-view 가 꺼져 있어서(application.yaml), 이 표시가 없으면
     *     메서드 중간에 연관된 데이터(예: 숙소 주인)를 꺼내려 할 때 에러가 날 수 있다.
     * - readOnly = true : "읽기만 한다"는 표시. 실수로 데이터가 바뀌는 것을 막고 조회 성능에도 유리하다.
     *
     * @param id 조회할 숙소 번호 (주소의 {id} 자리에 들어온 값)
     * @return 응답의 data 에 들어갈 숙소 상세 정보
     */
    @Transactional(readOnly = true)
    public AccommodationDetailResponse getDetail(Long id) {

        // 1) 삭제되지 않은 숙소를 번호로 찾는다. 없으면 "숙소 없음" 예외를 던진다.
        //    - orElseThrow : Optional 상자에 값이 있으면 꺼내고, 비어 있으면 괄호 안의 예외를 던진다.
        //    - 예외를 "던지기만" 하는 이유: 에러 응답(JSON)으로 바꾸는 일은 공통 예외 처리기
        //      (GlobalExceptionHandler)가 한 곳에서 맡는다. 덕분에 팀 전체의 에러 응답 모양이 같아진다.
        //    - ACCOMMODATION_NOT_FOUND 는 ErrorCode 에 404 로 정의되어 있다. (명세: 없거나 삭제된 숙소는 404)
        Accommodation accommodation = accommodationRepository.findActiveById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCOMMODATION_NOT_FOUND));

        // 2) 이 숙소의 이미지 주소 목록을 id 오름차순으로 가져온다. 이미지가 없으면 빈 목록이 온다.
        List<String> imageUrls = accommodationImageRepository.findUrlsByAccommodationId(id);

        // 3) 이 숙소의 편의시설을 가져와 응답 모양(FeatureInfo)으로 바꾼다.
        List<Feature> featureEntities = accommodationFeatureRepository.findFeaturesByAccommodationId(id);
        List<FeatureInfo> features = new ArrayList<>();
        for (Feature feature : featureEntities) {
            features.add(FeatureInfo.of(feature));
        }

        // 4) 리뷰 수와 평균 평점을 리뷰 서비스에서 받아 온다.
        //    ReviewSummary 는 (숙소 번호, 리뷰 수, 평균 평점) 세 값을 담은 상자다.
        //    - 삭제된 리뷰는 이미 빠져 있고, 평균은 소수 첫째 자리로 반올림되어 있다.
        //    - 리뷰가 한 건도 없으면 리뷰 수 0, 평균 평점 0.0 이 담겨 온다. (null 이 아니라서 따로 검사할 필요가 없다)
        ReviewSummary reviewSummary = reviewService.getReviewSummary(id);

        // 5) 이 숙소의 객실 목록을 응답 모양으로 만든다. (아래 메서드로 따로 빼 두었다)
        List<RoomInfo> rooms = getRoomInfos(id);

        // 6) 지금까지 모은 값들을 응답 모양(DTO)으로 묶어서 돌려준다.
        //    묶는 방법은 DTO 의 of 메서드에 모아 두었다.
        return AccommodationDetailResponse.of(accommodation, imageUrls, features,
                reviewSummary.averageRating(), reviewSummary.reviewCount(), rooms);
    }

    /**
     * 한 숙소의 객실들을 응답 모양(RoomInfo)의 목록으로 만든다.
     *
     * [private 메서드로 따로 뺀 이유]
     * getDetail 안에 전부 적으면 길어져서 "큰 흐름"이 한눈에 안 보인다.
     * 객실 부분만 떼어 이름을 붙여 두면 getDetail 은 1)~6) 순서만 읽어도 이해된다.
     * private 은 "이 클래스 안에서만 쓴다"는 뜻이다.
     *
     * [DB 조회 횟수] 객실 1번 + 객실 이미지 1번 + 객실 편의시설 1번 = 총 3번. 객실 수가 늘어도 3번 그대로다.
     */
    private List<RoomInfo> getRoomInfos(Long accommodationId) {

        // (1) 삭제되지 않은 객실들을 번호 순서대로 가져온다. 판매 중지 객실도 포함된다. (명세 6.2)
        List<Room> rooms = roomRepository.findActiveByAccommodationId(accommodationId);

        // (2) 이 숙소의 모든 객실 이미지를 한 번에 가져온다. (객실마다 따로 조회하지 않기 위해서)
        List<RoomImage> roomImages = roomImageRepository.findByAccommodationId(accommodationId);

        // (3) 가져온 이미지들을 "객실 번호 -> 그 객실의 이미지 주소 목록" 모양으로 나눠 담는다.
        //     - Map 은 "열쇠(key)로 값(value)을 찾는 사전" 같은 자료 구조다. 여기서는 열쇠가 객실 번호다.
        //     - 이렇게 정리해 두면 (6)에서 객실마다 자기 이미지를 바로 꺼낼 수 있다.
        Map<Long, List<String>> imageUrlsByRoomId = new HashMap<>();
        for (RoomImage roomImage : roomImages) {
            // 이 이미지가 어느 객실의 것인지 알아낸다.
            // (1)에서 객실들을 이미 가져왔기 때문에 여기서 DB 조회가 더 나가지 않는다.
            Long roomId = roomImage.getRoom().getId();

            // computeIfAbsent: 이 객실 번호의 목록이 아직 없으면 빈 목록을 새로 만들어 넣고, 있으면 그 목록을 꺼낸다.
            // 그렇게 얻은 목록에 이미지 주소를 하나 추가한다.
            // (roomImages 가 id 오름차순으로 왔으므로 객실별 목록도 자연히 id 오름차순이 된다)
            imageUrlsByRoomId.computeIfAbsent(roomId, key -> new ArrayList<>()).add(roomImage.getUrl());
        }

        // (4) 이 숙소의 모든 객실 편의시설 연결 정보를 한 번에 가져온다.
        List<RoomFeature> roomFeatures = roomFeatureRepository.findByAccommodationId(accommodationId);

        // (5) 이미지와 같은 방법으로 "객실 번호 -> 그 객실의 편의시설 목록" 모양으로 나눠 담는다.
        Map<Long, List<FeatureInfo>> featuresByRoomId = new HashMap<>();
        for (RoomFeature roomFeature : roomFeatures) {
            // 연결 행의 기본키는 (객실 번호, 편의시설 번호) 묶음이라, 그 묶음 안에서 객실 번호를 바로 꺼낼 수 있다.
            Long roomId = roomFeature.getId().getRoom_id();

            // 편의시설 엔티티를 응답 모양으로 바꿔서 그 객실의 목록에 추가한다.
            // (조회문에서 join fetch 로 편의시설을 함께 가져왔기 때문에 여기서 DB 조회가 더 나가지 않는다)
            featuresByRoomId.computeIfAbsent(roomId, key -> new ArrayList<>())
                    .add(FeatureInfo.of(roomFeature.getFeature()));
        }

        // (6) 객실 엔티티를 하나씩 응답 모양(RoomInfo)으로 바꾼다.
        List<RoomInfo> roomInfos = new ArrayList<>();
        for (Room room : rooms) {
            // getOrDefault: 이 객실의 목록이 사전에 있으면 그것을, 없으면 빈 목록(List.of())을 쓴다.
            // 이유: 이미지나 편의시설이 하나도 없는 객실은 사전에 들어 있지 않다.
            //       그대로 꺼내면 null 이 나오는데, 명세는 "없으면 빈 배열"이라서 빈 목록으로 바꿔 준다.
            List<String> roomImageUrls = imageUrlsByRoomId.getOrDefault(room.getId(), List.of());
            List<FeatureInfo> roomFeatureInfos = featuresByRoomId.getOrDefault(room.getId(), List.of());
            roomInfos.add(RoomInfo.of(room, roomImageUrls, roomFeatureInfos));
        }
        return roomInfos;
    }

    // 숙소 목록 조회·필터링 (명세 6.1, 이슈 #36)
    // 1) 조건에 맞는 숙소 id 를 한 페이지만큼 찾고, 2) 그 숙소들의 대표 이미지·최저가·리뷰 요약을 모아 붙인다.
    // 둘로 나눈 이유: 조건·정렬·페이징은 id 만으로 처리하고, 나머지 정보는 응답에 나갈 숙소에 대해서만 조회하기 위해서다.
    @Transactional(readOnly = true)
    public Page<AccommodationSummaryResponse> getList(AccommodationSearchCondition condition, Pageable pageable) {
        validatePriceRange(condition);
        validateDateRange(condition);
        List<Long> featureIds = validateFeatureIds(condition.featureIds());

        // 정렬은 조회문에 직접 적혀 있으므로 페이지 번호와 크기만 넘긴다.
        Pageable pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        Page<Long> idPage = searchIds(condition, featureIds, pageRequest);

        Map<Long, AccommodationSummaryResponse> summaryById = getSummaries(idPage.getContent());
        return idPage.map(summaryById::get);
    }

    //객실별 예약 불가 날짜 조회(명세 6.3 이슈 #80)
    @Transactional(readOnly = true)
    public ApiResponse<ReservedRooms> getReservedList(Long accommodationId,
                                                                           LocalDate from, LocalDate to, Long roomId){

        this.accommodationRepository.findActiveById(accommodationId)
                .orElseThrow(()->new BusinessException(ErrorCode.ACCOMMODATION_NOT_FOUND));
        //기본값이 오늘부터
        LocalDate start = from;
        if(from == null)
            start=LocalDate.now(this.clock);
        LocalDate end = to;
        if(end == null)
            end = start.plusDays(60);
        //90일보다 크거 end가 start보다 앞선경우
        if(ChronoUnit.DAYS.between(start,end)>90 || ChronoUnit.DAYS.between(start,end)<=0)
            throw new BusinessException(ErrorCode.INVALID_DATE_RANGE);


        List<Room> rooms = this.roomRepository.findActiveByAccommodationId(accommodationId);
        if(roomId != null){
            List<Room>filtered = new ArrayList<>();
            for(Room r:rooms){
                if(r.getId().equals(roomId))
                    filtered.add(r);
            }
            if(filtered.isEmpty())
                throw new BusinessException(ErrorCode.ROOM_NOT_FOUND);
            rooms = filtered;
        }

        //이거는 쿼리를 통해서 기간 내 예약만을 가져온것
        List<Reservation> reservationList = this.reservationRepository.findByAccommodationId(accommodationId, start, end,ACTIVE_RESERVATION_STATUSES);

        //room마다 예약된 날짜를 묶어본다
        ArrayList<RoomList> roomList = new ArrayList<>();
        for(Room room:rooms) {
            List<reservedRanges> ranges = new ArrayList<>();
            //room 아이디에 맞는 예약건수다 전부 add
            for (Reservation r : reservationList) {
                if (r.getRoom().getId().equals(room.getId()))
                    ranges.add(reservedRanges.from(r));
            }
            //add된 ranges를 반환
            roomList.add(new RoomList(room.getId(),room.getName(),ranges));
        }
        ReservedRooms dto = ReservedRooms.from(accommodationId,start,end,roomList);
        return ApiResponse.success(dto);
    }

    // 최저 가격이 최고 가격보다 크면 400 INVALID_PRICE_RANGE
    private void validatePriceRange(AccommodationSearchCondition condition) {
        Integer minPrice = condition.minPrice();
        Integer maxPrice = condition.maxPrice();
        if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
            throw new BusinessException(ErrorCode.INVALID_PRICE_RANGE);
        }
    }

    // 체크인·체크아웃은 함께 보내야 하고 체크아웃이 체크인보다 뒤여야 한다. 아니면 400 INVALID_DATE_RANGE
    private void validateDateRange(AccommodationSearchCondition condition) {
        LocalDate checkIn = condition.checkIn();
        LocalDate checkOut = condition.checkOut();
        if (checkIn == null && checkOut == null) {
            return;
        }
        if (checkIn == null || checkOut == null || !checkOut.isAfter(checkIn)) {
            throw new BusinessException(ErrorCode.INVALID_DATE_RANGE);
        }
    }

    // 편의시설 조건은 실제로 있는 "숙소용" id 만 받는다. 없는 id 나 객실용 id 가 섞이면 400 INVALID_FEATURE
    // 같은 id 를 여러 번 보내도 한 번으로 센다. 조건이 없으면 빈 목록을 돌려준다.
    private List<Long> validateFeatureIds(List<Long> featureIds) {
        if (featureIds == null || featureIds.isEmpty()) {
            return List.of();
        }
        if (featureIds.stream().anyMatch(Objects::isNull)) {
            throw new BusinessException(ErrorCode.INVALID_FEATURE);
        }
        List<Long> distinctIds = featureIds.stream().distinct().toList();
        List<Feature> features = featureRepository.findAllById(distinctIds);
        boolean allAccommodationFeatures = features.size() == distinctIds.size()
                && features.stream().allMatch(feature -> feature.getFeatureTarget() == FeatureTarget.ACCOMMODATION);
        if (!allAccommodationFeatures) {
            throw new BusinessException(ErrorCode.INVALID_FEATURE);
        }
        return distinctIds;
    }

    // 조건에 맞는 숙소 id 를 정렬 기준에 맞는 조회로 한 페이지만큼 찾는다.
    private Page<Long> searchIds(AccommodationSearchCondition condition, List<Long> featureIds, Pageable pageRequest) {
        // 지역을 빈 값으로 보내면 조건이 없는 것으로 본다.
        String region = (condition.region() == null || condition.region().isBlank()) ? null : condition.region();
        boolean featureFilter = !featureIds.isEmpty();
        List<Long> featureIdsParam = featureFilter ? featureIds : NO_FEATURE_IDS;
        long featureCount = featureIds.size();
        boolean roomFilter = condition.hasRoomCondition();
        boolean dateFilter = condition.hasDateCondition();

        return switch (condition.sort()) {
            case LATEST -> accommodationSearchRepository.searchIdsLatest(
                    region, condition.type(), featureFilter, featureIdsParam, featureCount,
                    roomFilter, condition.minPrice(), condition.maxPrice(), condition.guestCount(),
                    dateFilter, condition.checkIn(), condition.checkOut(), ACTIVE_RESERVATION_STATUSES, pageRequest);
            case PRICE_ASC -> accommodationSearchRepository.searchIdsPriceAsc(
                    region, condition.type(), featureFilter, featureIdsParam, featureCount,
                    roomFilter, condition.minPrice(), condition.maxPrice(), condition.guestCount(),
                    dateFilter, condition.checkIn(), condition.checkOut(), ACTIVE_RESERVATION_STATUSES, pageRequest);
            case PRICE_DESC -> accommodationSearchRepository.searchIdsPriceDesc(
                    region, condition.type(), featureFilter, featureIdsParam, featureCount,
                    roomFilter, condition.minPrice(), condition.maxPrice(), condition.guestCount(),
                    dateFilter, condition.checkIn(), condition.checkOut(), ACTIVE_RESERVATION_STATUSES, pageRequest);
        };
    }

    // 숙소 id 목록으로 목록 응답 항목을 만든다. (숙소 id -> 응답 항목)
    private Map<Long, AccommodationSummaryResponse> getSummaries(List<Long> accommodationIds) {
        if (accommodationIds.isEmpty()) {
            return Map.of();
        }

        // 최저가·대표 이미지 조회 결과의 각 행은 [숙소 id, 값] 두 칸짜리 배열이다.
        Map<Long, Integer> minPriceById = new HashMap<>();
        for (Object[] row : accommodationSearchRepository.findMinPrices(accommodationIds)) {
            minPriceById.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
        }
        Map<Long, String> thumbnailUrlById = new HashMap<>();
        for (Object[] row : accommodationSearchRepository.findThumbnails(accommodationIds)) {
            thumbnailUrlById.put(((Number) row[0]).longValue(), (String) row[1]);
        }
        Map<Long, ReviewSummary> reviewById = reviewService.getReviewSummaries(accommodationIds);

        // 판매 중인 객실이나 이미지가 없는 숙소는 위 사전에 없으므로 get 결과가 null 이다. (명세: 없으면 null)
        Map<Long, AccommodationSummaryResponse> summaryById = new HashMap<>();
        for (Accommodation accommodation : accommodationRepository.findAllById(accommodationIds)) {
            Long id = accommodation.getId();
            ReviewSummary review = reviewById.get(id);
            summaryById.put(id, AccommodationSummaryResponse.of(accommodation,
                    thumbnailUrlById.get(id), minPriceById.get(id), review.averageRating(), review.reviewCount()));
        }
        return summaryById;
    }
}
