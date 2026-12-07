package io.jessytsiriniaina.internalrequestmanagement.request;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.jessytsiriniaina.internalrequestmanagement.entity.Department;
import io.jessytsiriniaina.internalrequestmanagement.entity.RequestType;
import io.jessytsiriniaina.internalrequestmanagement.entity.User;
import io.jessytsiriniaina.internalrequestmanagement.enums.UserRole;
import io.jessytsiriniaina.internalrequestmanagement.repository.DepartmentRepository;
import io.jessytsiriniaina.internalrequestmanagement.repository.RequestTypeRepository;
import io.jessytsiriniaina.internalrequestmanagement.repository.UserRepository;
import io.jessytsiriniaina.internalrequestmanagement.security.JwtTokenProvider;
import io.jessytsiriniaina.internalrequestmanagement.security.UserPrincipal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RequestHardeningIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private DepartmentRepository departmentRepository;
    @Autowired
    private RequestTypeRepository requestTypeRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtTokenProvider tokenProvider;

    private RequestType requestType;
    private User employeeIt;
    private User managerIt;
    private User managerFinance;
    private User managerWithoutDepartment;
    private User admin;
    private String employeeItToken;
    private String managerItToken;
    private String managerFinanceToken;
    private String managerWithoutDepartmentToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        Department it = departmentRepository.findByNameIgnoreCase("IT").orElseThrow();
        Department finance = departmentRepository.findByNameIgnoreCase("Finance").orElseThrow();
        requestType = requestTypeRepository.findAll().stream()
                .filter(type -> type.getName().equals("LEAVE"))
                .findFirst()
                .orElseThrow();

        employeeIt = saveUser("Emp", "IT", UserRole.EMPLOYEE, it);
        managerIt = saveUser("Mgr", "IT", UserRole.MANAGER, it);
        managerFinance = saveUser("Mgr", "Finance", UserRole.MANAGER, finance);
        managerWithoutDepartment = saveUser("Mgr", "NoDept", UserRole.MANAGER, null);
        admin = saveUser("Admin", "Root", UserRole.ADMIN, null);

        employeeItToken = token(employeeIt);
        managerItToken = token(managerIt);
        managerFinanceToken = token(managerFinance);
        managerWithoutDepartmentToken = token(managerWithoutDepartment);
        adminToken = token(admin);
    }

    @Test
    void workflowAction_managerOtherDepartment_returnsForbidden() throws Exception {
        Long id = createRequest(employeeItToken, "IT request");

        mockMvc.perform(patch("/api/requests/{id}/start-progress", id)
                        .header("Authorization", "Bearer " + managerFinanceToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void workflowAction_managerWithoutDepartment_returnsForbidden() throws Exception {
        Long id = createRequest(employeeItToken, "IT request");

        mockMvc.perform(patch("/api/requests/{id}/start-progress", id)
                        .header("Authorization", "Bearer " + managerWithoutDepartmentToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void listRequests_managerWithoutDepartment_returnsForbidden() throws Exception {
        mockMvc.perform(get("/api/requests")
                        .header("Authorization", "Bearer " + managerWithoutDepartmentToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void includeDeleted_asEmployee_returnsForbidden() throws Exception {
        mockMvc.perform(get("/api/requests")
                        .header("Authorization", "Bearer " + employeeItToken)
                        .param("includeDeleted", "true"))
                .andExpect(status().isForbidden());
    }

    @Test
    void includeDeleted_asAdmin_returnsOk() throws Exception {
        mockMvc.perform(get("/api/requests")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("includeDeleted", "true"))
                .andExpect(status().isOk());
    }

    @Test
    void delete_approvedRequest_returnsConflict() throws Exception {
        Long id = createRequest(employeeItToken, "Approved request");
        startProgress(id, managerItToken);
        approve(id, managerItToken);

        mockMvc.perform(delete("/api/requests/{id}", id)
                        .header("Authorization", "Bearer " + employeeItToken))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidSort_returnsBadRequestEnvelope() throws Exception {
        mockMvc.perform(get("/api/requests")
                        .header("Authorization", "Bearer " + employeeItToken)
                        .param("sort", "password"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid sort property: password"));
    }

    @Test
    void oversizedPage_isCapped() throws Exception {
        mockMvc.perform(get("/api/requests")
                        .header("Authorization", "Bearer " + employeeItToken)
                        .param("size", "100000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void approve_systemCommentAuthoredByManager() throws Exception {
        Long id = createRequest(employeeItToken, "To approve");
        startProgress(id, managerItToken);
        approve(id, managerItToken);

        mockMvc.perform(get("/api/requests/{id}/comments", id)
                        .header("Authorization", "Bearer " + managerItToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].content").value("Request approved"))
                .andExpect(jsonPath("$.content[0].author.id").value(managerIt.getId()));
    }

    @Test
    void listComments_outsideReadScope_returnsForbidden() throws Exception {
        Long id = createRequest(employeeItToken, "IT request");

        mockMvc.perform(get("/api/requests/{id}/comments", id)
                        .header("Authorization", "Bearer " + managerFinanceToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void createComment_outsideReadScope_returnsForbidden() throws Exception {
        Long id = createRequest(employeeItToken, "IT request");

        mockMvc.perform(post("/api/requests/{id}/comments", id)
                        .header("Authorization", "Bearer " + managerFinanceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Out of scope\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void includeDeletedComments_asEmployee_returnsForbidden() throws Exception {
        Long id = createRequest(employeeItToken, "IT request");

        mockMvc.perform(get("/api/requests/{id}/comments", id)
                        .header("Authorization", "Bearer " + employeeItToken)
                        .param("includeDeleted", "true"))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteComment_managerOtherDepartment_returnsForbidden() throws Exception {
        Long requestId = createRequest(employeeItToken, "IT request");
        Long commentId = createComment(requestId, employeeItToken, "Mine");

        mockMvc.perform(delete("/api/requests/{requestId}/comments/{commentId}", requestId, commentId)
                        .header("Authorization", "Bearer " + managerFinanceToken))
                .andExpect(status().isForbidden());
    }

    private User saveUser(String firstName, String lastName, UserRole role, Department department) {
        return userRepository.save(new User(firstName, lastName,
                "user-" + UUID.randomUUID() + "@local.test",
                passwordEncoder.encode("password123"), role, department));
    }

    private String token(User user) {
        return tokenProvider.generateToken(UserPrincipal.fromEntity(user));
    }

    private Long createRequest(String token, String title) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","description":"Annual leave","priority":"MEDIUM","typeId":%d}
                                """.formatted(title, requestType.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        return com.jayway.jsonpath.JsonPath.parse(result.getResponse().getContentAsString())
                .read("$.id", Long.class);
    }

    private Long createComment(Long requestId, String token, String content) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/requests/{id}/comments", requestId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"%s\"}".formatted(content)))
                .andExpect(status().isCreated())
                .andReturn();
        return com.jayway.jsonpath.JsonPath.parse(result.getResponse().getContentAsString())
                .read("$.id", Long.class);
    }

    private void startProgress(Long id, String token) throws Exception {
        mockMvc.perform(patch("/api/requests/{id}/start-progress", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    private void approve(Long id, String token) throws Exception {
        mockMvc.perform(patch("/api/requests/{id}/approve", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }
}
