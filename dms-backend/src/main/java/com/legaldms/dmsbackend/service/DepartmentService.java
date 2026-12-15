package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.audit.AuditActions;
import com.legaldms.dmsbackend.audit.AuditService;
import com.legaldms.dmsbackend.domain.Department;
import com.legaldms.dmsbackend.repository.DepartmentRepository;
import com.legaldms.dmsbackend.security.AccessPolicy;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.web.ApiException;
import com.legaldms.dmsbackend.web.dto.UserDtos;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final AccessPolicy accessPolicy;
    private final AuditService auditService;

    public DepartmentService(DepartmentRepository departmentRepository, AccessPolicy accessPolicy,
                             AuditService auditService) {
        this.departmentRepository = departmentRepository;
        this.accessPolicy = accessPolicy;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<UserDtos.DepartmentResponse> list() {
        return departmentRepository.findAll(org.springframework.data.domain.Sort.by("name")).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public UserDtos.DepartmentResponse create(AuthUser actor, UserDtos.CreateDepartmentRequest request) {
        if (!accessPolicy.canManageDepartments(actor)) {
            throw new AccessDeniedException("Administrator access is required");
        }
        String name = request.name().trim();
        if (name.isEmpty()) {
            throw ApiException.badRequest("Department name cannot be blank");
        }
        if (departmentRepository.existsByNameIgnoreCase(name)) {
            throw ApiException.conflict("A department with this name already exists");
        }
        Department department = new Department();
        department.setName(name);
        department = departmentRepository.saveAndFlush(department);
        auditService.log(actor, AuditActions.DEPARTMENT_CREATED, "department", department.getId(), null,
                Map.of("name", department.getName()));
        return toResponse(department);
    }

    private UserDtos.DepartmentResponse toResponse(Department department) {
        return new UserDtos.DepartmentResponse(department.getId(), department.getName(), department.getCreatedAt());
    }
}
