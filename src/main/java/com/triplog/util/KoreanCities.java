package com.triplog.util;

import lombok.Getter;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;

/**
 * 한국 주요 도시 좌표 정보
 */
@Getter
public enum KoreanCities {
    // 광역시/특별시
    서울(37.5665, 126.9780),
    부산(35.1796, 129.0756),
    인천(37.4563, 126.7052),
    대구(35.8714, 128.6014),
    대전(36.3504, 127.3845),
    광주(35.1595, 126.8526),
    울산(35.5384, 129.3114),
    세종(36.4800, 127.2890),

    // 제주도
    제주(33.4996, 126.5312),
    제주도(33.4996, 126.5312),
    서귀포(33.2541, 126.5601),

    // 경기도 주요 도시
    수원(37.2636, 127.0286),
    성남(37.4201, 127.1262),
    고양(37.6584, 126.8320),
    용인(37.2411, 127.1776),
    화성(37.1990, 126.8311),
    평택(36.9921, 127.1126),
    파주(37.7599, 126.7800),
    안양(37.3943, 126.9568),

    // 강원도
    춘천(37.8813, 127.7298),
    강릉(37.7519, 128.8761),
    속초(38.2070, 128.5918),
    원주(37.3422, 127.9202),
    동해(37.5247, 129.1143),

    // 충청도
    청주(36.6424, 127.4890),
    천안(36.8151, 127.1139),
    아산(36.7898, 127.0018),
    공주(36.4465, 127.1189),
    보령(36.3334, 126.6129),

    // 전라도
    전주(35.8242, 127.1479),
    군산(35.9674, 126.7366),
    익산(35.9484, 126.9548),
    목포(34.8118, 126.3922),
    여수(34.7604, 127.6622),
    순천(34.9506, 127.4872),

    // 경상도
    포항(36.0190, 129.3435),
    경주(35.8562, 129.2247),
    안동(36.5684, 128.7294),
    구미(36.1195, 128.3445),
    창원(35.2279, 128.6820),
    진주(35.1800, 128.1076),
    통영(34.8544, 128.4331),
    거제(34.8806, 128.6212);

    private final BigDecimal latitude;
    private final BigDecimal longitude;

    KoreanCities(double latitude, double longitude) {
        this.latitude = new BigDecimal(latitude);
        this.longitude = new BigDecimal(longitude);
    }

    /**
     * 도시 이름으로 좌표 찾기
     *
     * @param cityName 도시 이름 (예: "서울", "부산")
     * @return 도시 좌표 (Optional)
     */
    public static Optional<KoreanCities> findByName(String cityName) {
        if (cityName == null || cityName.trim().isEmpty()) {
            return Optional.empty();
        }

        String normalizedName = cityName.trim();

        return Arrays.stream(values())
                .filter(city -> city.name().equals(normalizedName) ||
                               city.name().contains(normalizedName) ||
                               normalizedName.contains(city.name()))
                .findFirst();
    }

    /**
     * 도시 이름으로 좌표 가져오기 (null-safe)
     *
     * @param cityName 도시 이름
     * @return 도시 좌표 (없으면 null)
     */
    public static Coordinate getCoordinate(String cityName) {
        return findByName(cityName)
                .map(city -> new Coordinate(city.getLatitude(), city.getLongitude()))
                .orElse(null);
    }

    /**
     * 좌표 클래스
     */
    public static class Coordinate {
        private final BigDecimal latitude;
        private final BigDecimal longitude;

        public Coordinate(BigDecimal latitude, BigDecimal longitude) {
            this.latitude = latitude;
            this.longitude = longitude;
        }

        public BigDecimal getLatitude() {
            return latitude;
        }

        public BigDecimal getLongitude() {
            return longitude;
        }
    }
}
