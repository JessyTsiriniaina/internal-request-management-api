package io.jessytsiriniaina.internalrequestmanagement.validation;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.jessytsiriniaina.internalrequestmanagement.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

class PageableValidatorTest {

    @Test
    void allowedSortProperty_doesNotThrow() {
        PageRequest pageable = PageRequest.of(0, 10, Sort.by("updatedAt").descending());
        assertDoesNotThrow(() -> PageableValidator.validate(pageable, PageableValidator.REQUEST_SORT));
    }

    @Test
    void disallowedSortProperty_throwsBadRequest() {
        PageRequest pageable = PageRequest.of(0, 10, Sort.by("password"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> PageableValidator.validate(pageable, PageableValidator.REQUEST_SORT));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void nestedSortProperty_throwsBadRequest() {
        PageRequest pageable = PageRequest.of(0, 10, Sort.by("createdBy.password"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> PageableValidator.validate(pageable, PageableValidator.REQUEST_SORT));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void unsortedPageable_doesNotThrow() {
        PageRequest pageable = PageRequest.of(0, 10);
        assertDoesNotThrow(() -> PageableValidator.validate(pageable, PageableValidator.COMMENT_SORT));
    }
}
