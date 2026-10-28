package com.ec.platform.auth;

import com.ec.platform.user.Role;
import com.ec.platform.user.User;
import com.ec.platform.user.UserRepository;
import com.ec.platform.user.UserStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @AfterEach
    void cleanup() {
        userRepository.findByUsername("disabled_test").ifPresent(userRepository::delete);
    }

    @Test
    void consumerCanLoginReadMeAndCannotAccessMerchantEndpoint() throws Exception {
        MvcResult result = mockMvc.perform(loginRequest("consumer", "Consumer@123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.username").value("consumer"))
                .andExpect(jsonPath("$.data.role").value("CONSUMER"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session, "登录后应建立会话");

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("小达"));

        mockMvc.perform(get("/api/role/consumer").session(session))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/role/merchant").session(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("没有权限访问该资源"));
    }

    @Test
    void allThreeRolesCanLogin() throws Exception {
        String[][] accounts = {
                {"consumer", "Consumer@123", "CONSUMER"},
                {"merchant", "Merchant@123", "MERCHANT"},
                {"admin", "Admin@123", "ADMIN"}
        };
        for (String[] account : accounts) {
            mockMvc.perform(loginRequest(account[0], account[1]))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.role").value(account[2]));
        }
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mockMvc.perform(loginRequest("consumer", "wrong-password"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("用户名或密码错误"));
    }

    @Test
    void disabledUserCannotLogin() throws Exception {
        User user = new User();
        user.setUsername("disabled_test");
        user.setPasswordHash(passwordEncoder.encode("Disabled@123"));
        user.setRole(Role.CONSUMER);
        user.setNickname("禁用用户");
        user.setStatus(UserStatus.DISABLED);
        userRepository.save(user);

        mockMvc.perform(loginRequest("disabled_test", "Disabled@123"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/role/admin"))
                .andExpect(status().isUnauthorized());
    }

    private MockHttpServletRequestBuilder loginRequest(String username, String password) throws Exception {
        return post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "username", username,
                        "password", password
                )));
    }
}
