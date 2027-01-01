package com.quicktrack.service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import com.quicktrack.dto.PageResponse;
import com.quicktrack.model.Parcel;
import com.quicktrack.model.ParcelStatus;

@Service
public class ParcelQueryService {
    private final MongoTemplate mongo;

    public ParcelQueryService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @SuppressWarnings("null")
    public PageResponse<Parcel> search(String term, ParcelStatus status, String customerId, String staffId,
            int requestedPage, int requestedSize) {
        return search(term, status, customerId, staffId, null, null, requestedPage, requestedSize);
    }

    @SuppressWarnings("null")
    public PageResponse<Parcel> search(String term, ParcelStatus status, String customerId, String staffId,
            Instant createdFrom, Instant createdBefore, int requestedPage, int requestedSize) {
        int page = Math.max(0, requestedPage);
        int size = Math.max(1, Math.min(100, requestedSize));
        List<Criteria> filters = new ArrayList<>();
        if (customerId != null)
            filters.add(Criteria.where("customerId").is(customerId));
        if (staffId != null)
            filters.add(Criteria.where("assignedStaffId").is(staffId));
        if (createdFrom != null || createdBefore != null) {
            Criteria createdAt = Criteria.where("createdAt");
            if (createdFrom != null)
                createdAt.gte(createdFrom);
            if (createdBefore != null)
                createdAt.lt(createdBefore);
            filters.add(createdAt);
        }
        if (status != null)
            filters.add(Criteria.where("status").is(status));
        if (term != null && !term.isBlank()) {
            String regex = ".*" + Pattern.quote(term.trim()) + ".*";
            filters.add(new Criteria().orOperator(
                    Criteria.where("trackingNumber").regex(regex, "i"),
                    Criteria.where("description").regex(regex, "i"),
                    Criteria.where("deliveryAddress").regex(regex, "i"),
                    Criteria.where("pickupAddress").regex(regex, "i")));
        }
        Query query = new Query();
        if (!filters.isEmpty())
            query.addCriteria(new Criteria().andOperator(filters.toArray(Criteria[]::new)));
        long total = mongo.count(query, Parcel.class);
        query.with(PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<Parcel> results = mongo.find(query, Parcel.class);
        return new PageResponse<>(results, page, size, total, (int) Math.ceil((double) total / size));
    }

    public Map<String, Object> customerSummary(String customerId) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (ParcelStatus status : ParcelStatus.values()) {
            Query query = Query.query(Criteria.where("customerId").is(customerId).and("status").is(status));
            counts.put(status.name(), mongo.count(query, Parcel.class));
        }
        return Map.of("totalParcels",
                mongo.count(Query.query(Criteria.where("customerId").is(customerId)), Parcel.class),
                "statusCounts", counts);
    }
}
