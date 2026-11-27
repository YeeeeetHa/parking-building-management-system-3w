package com.parking_service.parking_service.parkingplot;

import com.parking_service.parking_service.account.Account;
import com.parking_service.parking_service.account.AccountType;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/**
 * Dynamic specifications for public interactive map queries and admin plot moderation.
 */
public final class ParkingPlotSpecifications {

    private ParkingPlotSpecifications() {
    }

    public static Specification<ParkingPlot> publicMapFilter(
            String q,
            String city,
            Short vehicleTypeId,
            BigDecimal maxBaseFee,
            Boolean open24h,
            List<String> amenities,
            BigDecimal minLat,
            BigDecimal maxLat,
            BigDecimal minLng,
            BigDecimal maxLng) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Map Visibility Invariant: PUBLISHED + ACTIVE PARKING_OWNER with profile_completed = TRUE
            Join<ParkingPlot, Account> ownerJoin = root.join("owner", JoinType.INNER);
            predicates.add(cb.equal(root.get("status"), "PUBLISHED"));
            predicates.add(cb.equal(ownerJoin.get("accountType"), AccountType.PARKING_OWNER));
            predicates.add(cb.equal(cb.upper(ownerJoin.get("status")), "ACTIVE"));
            predicates.add(cb.isTrue(ownerJoin.get("profileCompleted")));

            if (q != null && !q.trim().isEmpty()) {
                String pattern = "%" + escapeLike(q.trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(root.get("name"), cb.literal(""))), pattern, '\\'),
                        cb.like(cb.lower(cb.coalesce(root.get("addressLine"), cb.literal(""))), pattern, '\\'),
                        cb.like(cb.lower(cb.coalesce(root.get("wardDistrict"), cb.literal(""))), pattern, '\\'),
                        cb.like(cb.lower(cb.coalesce(root.get("city"), cb.literal(""))), pattern, '\\')));
            }

            if (city != null && !city.trim().isEmpty()) {
                predicates.add(cb.equal(
                        cb.lower(cb.coalesce(root.get("city"), cb.literal(""))),
                        city.trim().toLowerCase(Locale.ROOT)));
            }

            if (Boolean.TRUE.equals(open24h)) {
                predicates.add(cb.isTrue(root.get("open24h")));
            }

            if (minLat != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("latitude"), minLat));
            }
            if (maxLat != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("latitude"), maxLat));
            }
            if (minLng != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("longitude"), minLng));
            }
            if (maxLng != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("longitude"), maxLng));
            }

            if (vehicleTypeId != null || maxBaseFee != null) {
                Subquery<Integer> feeSub = query.subquery(Integer.class);
                Root<ParkingPlotVehicleFee> feeRoot = feeSub.from(ParkingPlotVehicleFee.class);
                List<Predicate> feePreds = new ArrayList<>();
                feePreds.add(cb.equal(feeRoot.get("plot").get("plotId"), root.get("plotId")));
                feePreds.add(cb.isTrue(feeRoot.get("active")));
                if (vehicleTypeId != null) {
                    feePreds.add(cb.equal(feeRoot.get("vehicleType").get("vehicleTypeId"), vehicleTypeId));
                }
                if (maxBaseFee != null) {
                    feePreds.add(cb.lessThanOrEqualTo(feeRoot.get("baseFee"), maxBaseFee));
                }
                feeSub.select(cb.literal(1)).where(feePreds.toArray(new Predicate[0]));
                predicates.add(cb.exists(feeSub));
            }

            if (amenities != null && !amenities.isEmpty()) {
                for (String code : amenities) {
                    Subquery<Integer> amSub = query.subquery(Integer.class);
                    Root<ParkingPlotAmenity> amRoot = amSub.from(ParkingPlotAmenity.class);
                    amSub.select(cb.literal(1)).where(
                            cb.equal(amRoot.get("id").get("plotId"), root.get("plotId")),
                            cb.equal(amRoot.get("id").get("amenityCode"), code));
                    predicates.add(cb.exists(amSub));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<ParkingPlot> adminFilter(
            String status,
            String city,
            Integer ownerAccountId,
            String q) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            Join<ParkingPlot, Account> ownerJoin = root.join("owner", JoinType.LEFT);

            if (status != null && !status.trim().isEmpty() && !"ALL".equalsIgnoreCase(status.trim())) {
                predicates.add(cb.equal(
                        cb.upper(root.get("status")),
                        status.trim().toUpperCase(Locale.ROOT)));
            }
            if (city != null && !city.trim().isEmpty()) {
                predicates.add(cb.equal(
                        cb.lower(cb.coalesce(root.get("city"), cb.literal(""))),
                        city.trim().toLowerCase(Locale.ROOT)));
            }
            if (ownerAccountId != null) {
                predicates.add(cb.equal(ownerJoin.get("accountId"), ownerAccountId));
            }
            if (q != null && !q.trim().isEmpty()) {
                String pattern = "%" + escapeLike(q.trim().toLowerCase(Locale.ROOT)) + "%";
                Expression<String> nameExpr = cb.lower(cb.coalesce(root.get("name"), cb.literal("")));
                Expression<String> addrExpr = cb.lower(cb.coalesce(root.get("addressLine"), cb.literal("")));
                Expression<String> ownerNameExpr = cb.lower(cb.coalesce(ownerJoin.get("name"), cb.literal("")));
                Expression<String> bizExpr = cb.lower(cb.coalesce(ownerJoin.get("businessName"), cb.literal("")));
                predicates.add(cb.or(
                        cb.like(nameExpr, pattern, '\\'),
                        cb.like(addrExpr, pattern, '\\'),
                        cb.like(ownerNameExpr, pattern, '\\'),
                        cb.like(bizExpr, pattern, '\\')));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
