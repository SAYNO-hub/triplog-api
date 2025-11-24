package com.triplog.util;

import java.math.BigDecimal;

/**
 * 지리 좌표 계산 유틸리티
 */
public class GeoUtils {

    private static final double EARTH_RADIUS_KM = 6371.0; // 지구 반지름 (km)

    /**
     * Haversine formula를 사용하여 두 좌표 사이의 거리를 계산합니다.
     *
     * @param lat1 첫 번째 지점의 위도
     * @param lng1 첫 번째 지점의 경도
     * @param lat2 두 번째 지점의 위도
     * @param lng2 두 번째 지점의 경도
     * @return 두 지점 사이의 거리 (km)
     */
    public static double calculateDistance(BigDecimal lat1, BigDecimal lng1,
                                           BigDecimal lat2, BigDecimal lng2) {
        if (lat1 == null || lng1 == null || lat2 == null || lng2 == null) {
            return Double.MAX_VALUE; // null이면 무한대 거리로 처리
        }

        double dLat = Math.toRadians(lat2.doubleValue() - lat1.doubleValue());
        double dLng = Math.toRadians(lng2.doubleValue() - lng1.doubleValue());

        double lat1Rad = Math.toRadians(lat1.doubleValue());
        double lat2Rad = Math.toRadians(lat2.doubleValue());

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                   Math.sin(dLng / 2) * Math.sin(dLng / 2) *
                   Math.cos(lat1Rad) * Math.cos(lat2Rad);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return EARTH_RADIUS_KM * c;
    }

    /**
     * 두 좌표 사이의 거리가 주어진 반경 내에 있는지 확인합니다.
     *
     * @param lat1 첫 번째 지점의 위도
     * @param lng1 첫 번째 지점의 경도
     * @param lat2 두 번째 지점의 위도
     * @param lng2 두 번째 지점의 경도
     * @param radiusKm 반경 (km)
     * @return 반경 내에 있으면 true
     */
    public static boolean isWithinRadius(BigDecimal lat1, BigDecimal lng1,
                                         BigDecimal lat2, BigDecimal lng2,
                                         double radiusKm) {
        return calculateDistance(lat1, lng1, lat2, lng2) <= radiusKm;
    }
}
