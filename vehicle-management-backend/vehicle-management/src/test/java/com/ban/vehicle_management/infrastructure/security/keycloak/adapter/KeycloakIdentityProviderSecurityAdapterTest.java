package com.ban.vehicle_management.infrastructure.security.keycloak.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.ban.vehicle_management.application.iam.account.model.command.CreateProvisionedAccountCommand;
import com.ban.vehicle_management.application.iam.account.model.command.RegisterAccountCommand;
import com.ban.vehicle_management.domain.iam.account.model.Account;
import com.ban.vehicle_management.shared.enumeration.iam.AdminProvisionableAccountRoleCode;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.ServiceUnavailableException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.client.HttpClientErrorException;

class KeycloakIdentityProviderSecurityAdapterTest {

    @Test
    void shouldTranslateEmailConflictThroughTheHttpAdapter() {
        KeycloakIdentityProviderSecurityAdapter adapter = new KeycloakIdentityProviderSecurityAdapter(
                "http://localhost:8081", "vehicle-management", "frontend", "", "admin", "secret");
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ReflectionTestUtils.setField(adapter, "restClient", builder.build());
        server.expect(requestTo("http://localhost:8081/realms/vehicle-management/protocol/openid-connect/token"))
                .andRespond(withSuccess("{\"access_token\":\"test-token\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://localhost:8081/admin/realms/vehicle-management/users"))
                .andRespond(withStatus(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorMessage\":\"User exists with same email\"}"));

        ConflictException error = assertThrows(ConflictException.class, () -> adapter.createUser(
                new RegisterAccountCommand("customer01", "customer01@example.com", "Secret123!", "Nguyen Van A")));

        assertEquals("EMAIL_ALREADY_EXISTS", error.code());
        assertEquals("email", error.field());
        assertEquals("Email này đã được sử dụng. Vui lòng dùng email khác hoặc đăng nhập.", error.getMessage());
        server.verify();
    }

    @Test
    void shouldIdentifyUsernameConflictWithoutEchoingTheProviderBody() {
        ConflictException error = assertInstanceOf(ConflictException.class,
                translate(HttpStatus.CONFLICT, "{\"errorMessage\":\"User exists with same username\"}"));
        assertEquals("USERNAME_ALREADY_EXISTS", error.code());
        assertEquals("username", error.field());
        assertEquals("Tên đăng nhập đã tồn tại. Vui lòng chọn tên khác.", error.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "<html>private proxy details</html>", "{\"errorMessage\":\"unknown constraint details\"}"})
    void shouldUseSafeConflictFallbackForUnknownProviderResponses(String body) {
        ConflictException error = assertInstanceOf(ConflictException.class, translate(HttpStatus.CONFLICT, body));
        assertEquals("ACCOUNT_ALREADY_EXISTS", error.code());
        assertEquals(null, error.field());
        assertEquals("Email hoặc tên đăng nhập đã được sử dụng. Vui lòng kiểm tra lại.", error.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"errorMessage\":\"Password policy not met\"}", "{\"error\":\"invalidPasswordMinLengthMessage\"}", "{\"errorMessage\":\"Invalid password: minimum length 12.\"}"})
    void shouldIdentifyPasswordPolicyRejection(String body) {
        BadRequestException error = assertInstanceOf(BadRequestException.class, translate(HttpStatus.BAD_REQUEST, body));
        assertEquals("PASSWORD_POLICY_VIOLATION", error.code());
        assertEquals("password", error.field());
        assertEquals("Mật khẩu chưa đáp ứng chính sách bảo mật của hệ thống. Vui lòng chọn mật khẩu khác.", error.getMessage());
    }

    @Test
    void shouldIdentifyTheInvalidEmailFieldInKeycloakValidationArray() {
        BadRequestException error = assertInstanceOf(BadRequestException.class,
                translate(HttpStatus.BAD_REQUEST, "[{\"field\":\"email\",\"errorMessage\":\"error-invalid-email\"}]"));
        assertEquals("AUTH_INVALID_INPUT", error.code());
        assertEquals("email", error.field());
    }

    @Test
    void shouldNotExposeUnexpectedBadRequestDetails() {
        BadRequestException error = assertInstanceOf(BadRequestException.class,
                translate(HttpStatus.BAD_REQUEST, "{\"errorMessage\":\"internal server configuration\"}"));
        assertEquals("REGISTRATION_REJECTED", error.code());
        assertEquals("Thông tin đăng ký không được chấp nhận. Vui lòng kiểm tra lại tên đăng nhập, email và mật khẩu.", error.getMessage());
    }

    @Test
    void shouldTreatServiceCredentialsFailureAsAnUnavailableRegistrationService() {
        assertInstanceOf(ServiceUnavailableException.class,
                translate(HttpStatus.UNAUTHORIZED, "{\"error\":\"invalid_client\"}"));
        assertInstanceOf(ServiceUnavailableException.class,
                translate(HttpStatus.BAD_REQUEST, "{\"error\":\"invalid_client\"}"));
    }

    private RuntimeException translate(HttpStatus status, String body) {
        return KeycloakIdentityProviderSecurityAdapter.translateCreateUserError(HttpClientErrorException.create(
                status, status.getReasonPhrase(), HttpHeaders.EMPTY, body.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldIncludeFullNameWhenBuildingRegisterUserRequestBody() {
        Map<String, Object> requestBody = KeycloakIdentityProviderSecurityAdapter.buildRegisterUserRequestBody(
                new RegisterAccountCommand(
                        "customer01",
                        "customer01@example.com",
                        "Secret123!",
                        "Nguyen Van A"
                )
        );

        Map<String, List<String>> attributes = (Map<String, List<String>>) requestBody.get("attributes");

        assertEquals("Nguyen Van A", requestBody.get("firstName"));
        assertEquals(List.of("Nguyen Van A"), attributes.get("full_name"));
        assertEquals(List.of("vehicle-management"), attributes.get("source"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldIncludeFullNameWhenBuildingProvisionedUserRequestBody() {
        Account account = new Account();
        account.setUsername("employee01");
        account.setEmail("employee01@example.com");

        Map<String, Object> requestBody = KeycloakIdentityProviderSecurityAdapter.buildProvisionedUserRequestBody(
                new CreateProvisionedAccountCommand(
                        account,
                        null,
                        AdminProvisionableAccountRoleCode.EMPLOYEE,
                        "Tran Thi B"
                )
        );

        Map<String, List<String>> attributes = (Map<String, List<String>>) requestBody.get("attributes");

        assertEquals("Tran Thi B", requestBody.get("firstName"));
        assertEquals(List.of("Tran Thi B"), attributes.get("full_name"));
        assertEquals(List.of("PROVISIONED"), attributes.get("account_type"));
    }

    @Test
    void shouldIncludeKeycloakResponseBodyWhenAvailable() {
        HttpClientErrorException exception = HttpClientErrorException.create(
                HttpStatus.BAD_REQUEST,
                "Bad Request",
                HttpHeaders.EMPTY,
                "{\"errorMessage\":\"Password policy not met\"}".getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8
        );

        String message = KeycloakIdentityProviderSecurityAdapter.buildKeycloakClientErrorMessage(
                "Failed to create Keycloak user",
                exception
        );

        assertEquals(
                "Failed to create Keycloak user: {\"errorMessage\":\"Password policy not met\"}",
                message
        );
    }

    @Test
    void shouldFallbackToStatusCodeWhenKeycloakResponseBodyIsBlank() {
        HttpClientErrorException exception = HttpClientErrorException.create(
                HttpStatus.BAD_REQUEST,
                "Bad Request",
                HttpHeaders.EMPTY,
                new byte[0],
                StandardCharsets.UTF_8
        );

        String message = KeycloakIdentityProviderSecurityAdapter.buildKeycloakClientErrorMessage(
                "Failed to create Keycloak user",
                exception
        );

        assertEquals("Failed to create Keycloak user (Keycloak status: 400)", message);
    }

    @Test
    void shouldDescribeLikelyMissingServiceAccountRolesForForbiddenAdminAction() {
        KeycloakIdentityProviderSecurityAdapter adapter = new KeycloakIdentityProviderSecurityAdapter(
                "http://localhost:8081",
                "vehicle-management",
                "vehicle-management-frontend",
                "http://localhost:5173/login",
                "vehicle-management-admin-service",
                "secret"
        );

        String message = adapter.buildKeycloakAdminForbiddenMessage("create users");

        assertEquals(
                "Keycloak admin client 'vehicle-management-admin-service' does not have permission to create users. "
                        + "Check Service account roles in realm-management, especially manage-users, view-users, and query-users.",
                message
        );
    }
}
