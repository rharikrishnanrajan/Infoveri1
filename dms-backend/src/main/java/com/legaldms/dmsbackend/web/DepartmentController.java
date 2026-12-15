package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.service.DepartmentService;
import com.legaldms.dmsbackend.web.dto.UserDtos;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/departments")
public class DepartmentController {

    private final DepartmentService departmentService;

    public DepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public List<UserDtos.DepartmentResponse> list() {
        return departmentService.list();
    }

    @PostMapping
    @PreAuthorize("@accessPolicy.canManageDepartments(principal)")
    @ResponseStatus(HttpStatus.CREATED)
    public UserDtos.DepartmentResponse create(@AuthenticationPrincipal AuthUser actor,
                                              @Valid @RequestBody UserDtos.CreateDepartmentRequest request) {
        return departmentService.create(actor, request);
    }
}
