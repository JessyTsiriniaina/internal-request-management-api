package io.jessytsiriniaina.internalrequestmanagement.validation;

import io.jessytsiriniaina.internalrequestmanagement.exception.BusinessException;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

public final class PageableValidator {

    public static final Set<String> REQUEST_SORT = Set.of(
            "id", "title", "status", "priority", "createdAt", "updatedAt",
            "startedAt", "approvedAt", "rejectedAt", "cancelledAt");

    public static final Set<String> COMMENT_SORT = Set.of("id", "createdAt");

    public static final Set<String> DEPARTMENT_SORT = Set.of("id", "name");

    public static final Set<String> USER_SORT = Set.of(
            "id", "firstName", "lastName", "email", "role", "createdAt", "updatedAt");

    private PageableValidator() {}

    public static void validate(Pageable pageable, Set<String> allowedSortProperties) {
        if (pageable == null || pageable.isUnpaged()) {
            return;
        }
        for (Sort.Order order : pageable.getSort()) {
            if (!allowedSortProperties.contains(order.getProperty())) {
                throw new BusinessException(
                        HttpStatus.BAD_REQUEST, "Invalid sort property: " + order.getProperty());
            }
        }
    }
}
