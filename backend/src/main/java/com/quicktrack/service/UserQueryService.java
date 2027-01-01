package com.quicktrack.service;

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
import com.quicktrack.dto.UserResponse;
import com.quicktrack.model.Role;
import com.quicktrack.model.User;

@Service
public class UserQueryService {
    private final MongoTemplate mongo;

    public UserQueryService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @SuppressWarnings("null")
    public PageResponse<UserResponse> search(String term, Role role, Boolean active, int requestedPage,
            int requestedSize) {
        int page = Math.max(0, requestedPage);
        int size = Math.max(1, Math.min(100, requestedSize));
        List<Criteria> filters = new ArrayList<>();
        if (role != null)
            filters.add(Criteria.where("role").is(role));
        if (active != null)
            filters.add(Criteria.where("active").is(active));
        if (term != null && !term.isBlank()) {
            String regex = ".*" + Pattern.quote(term.trim()) + ".*";
            filters.add(new Criteria().orOperator(Criteria.where("fullName").regex(regex, "i"),
                    Criteria.where("email").regex(regex, "i"), Criteria.where("phone").regex(regex, "i")));
        }
        Query query = new Query();
        if (!filters.isEmpty())
            query.addCriteria(new Criteria().andOperator(filters.toArray(Criteria[]::new)));
        long total = mongo.count(query, User.class);
        query.with(PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<UserResponse> content = mongo.find(query, User.class).stream()
                .map(user -> new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(),
                        user.getRole(),
                        user.isActive(), user.getCreatedAt()))
                .toList();
        return new PageResponse<>(content, page, size, total, (int) Math.ceil((double) total / size));
    }
}
