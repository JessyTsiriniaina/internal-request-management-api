package io.jessytsiriniaina.internalrequestmanagement.security;

import io.jessytsiriniaina.internalrequestmanagement.entity.Request;
import io.jessytsiriniaina.internalrequestmanagement.entity.User;
import io.jessytsiriniaina.internalrequestmanagement.enums.UserRole;
import io.jessytsiriniaina.internalrequestmanagement.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class RequestAccessGuard {

    private RequestAccessGuard() {}

    public static void checkReadAccess(Request request, UserPrincipal principal) {
        if (principal == null) {
            throw forbidden("Authentication required");
        }
        if (principal.getRole() == UserRole.ADMIN) {
            return;
        }
        if (principal.getRole() == UserRole.MANAGER) {
            checkManagerScope(request, principal);
            return;
        }
        if (!isCreator(request, principal) && !isAssignee(request, principal)) {
            throw forbidden("You can only view your own requests");
        }
    }

    public static void checkManageAccess(Request request, UserPrincipal principal) {
        if (principal == null) {
            throw forbidden("Authentication required");
        }
        if (principal.getRole() == UserRole.ADMIN) {
            return;
        }
        if (principal.getRole() != UserRole.MANAGER) {
            throw forbidden("Only MANAGER or ADMIN can perform this action");
        }
        checkManagerScope(request, principal);
    }

    public static void checkListScope(UserPrincipal principal) {
        if (principal == null) {
            throw forbidden("Authentication required");
        }
        if (principal.getRole() == UserRole.MANAGER && principal.getDepartmentId() == null) {
            throw forbidden("Manager has no department");
        }
    }

    public static void checkIncludeDeleted(Boolean includeDeleted, UserPrincipal principal) {
        if (Boolean.TRUE.equals(includeDeleted)
                && (principal == null || principal.getRole() != UserRole.ADMIN)) {
            throw forbidden("Only ADMIN can include deleted records");
        }
    }

    private static void checkManagerScope(Request request, UserPrincipal principal) {
        Long departmentId = principal.getDepartmentId();
        if (departmentId == null) {
            throw forbidden("Manager has no department");
        }
        if (isCreator(request, principal) || isAssignee(request, principal)) {
            return;
        }
        User creator = request.getCreatedBy();
        if (creator != null
                && creator.getDepartment() != null
                && departmentId.equals(creator.getDepartment().getId())) {
            return;
        }
        throw forbidden("Managers can only access requests from their department");
    }

    private static boolean isCreator(Request request, UserPrincipal principal) {
        return request.getCreatedBy() != null && request.getCreatedBy().getId().equals(principal.getId());
    }

    private static boolean isAssignee(Request request, UserPrincipal principal) {
        return request.getAssignedTo() != null && request.getAssignedTo().getId().equals(principal.getId());
    }

    private static BusinessException forbidden(String message) {
        return new BusinessException(HttpStatus.FORBIDDEN, message);
    }
}
