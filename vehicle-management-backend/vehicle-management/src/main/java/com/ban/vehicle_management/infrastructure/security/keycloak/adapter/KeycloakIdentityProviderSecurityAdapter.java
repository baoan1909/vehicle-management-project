package com.ban.vehicle_management.infrastructure.security.keycloak.adapter;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.ban.vehicle_management.application.iam.account.model.command.CreateProvisionedAccountCommand;
import com.ban.vehicle_management.application.iam.account.model.command.RegisterAccountCommand;
import com.ban.vehicle_management.application.iam.account.model.security.FederatedIdentityInfo;
import com.ban.vehicle_management.application.iam.account.port.out.IdentityProviderAdminPortOut;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.ServiceUnavailableException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class KeycloakIdentityProviderSecurityAdapter implements IdentityProviderAdminPortOut {

    private static final Logger LOGGER = LoggerFactory.getLogger(KeycloakIdentityProviderSecurityAdapter.class);
    private static final ObjectMapper ERROR_JSON = new ObjectMapper();

    private final RestClient restClient;
    private final String baseUrl;
    private final String realm;
    private final String frontendClientId;
    private final String postActionRedirectUri;
    private final String adminClientId;
    private final String adminClientSecret;

    public KeycloakIdentityProviderSecurityAdapter(
            @Value("${app.keycloak.base-url}") String baseUrl,
            @Value("${app.keycloak.realm}") String realm,
            @Value("${app.keycloak.frontend-client-id}") String frontendClientId,
            @Value("${app.keycloak.post-action-redirect-uri:}") String postActionRedirectUri,
            @Value("${app.keycloak.admin-client-id}") String adminClientId,
            @Value("${app.keycloak.admin-client-secret}") String adminClientSecret
    ) {
        this.restClient = RestClient.builder().build();
        this.baseUrl = baseUrl;
        this.realm = realm;
        this.frontendClientId = frontendClientId;
        this.postActionRedirectUri = postActionRedirectUri;
        this.adminClientId = adminClientId;
        this.adminClientSecret = adminClientSecret;
    }

    @Override
    public String createUser(RegisterAccountCommand command) {
        return createKeycloakUser(buildRegisterUserRequestBody(command));
    }

    @Override
    public String createProvisionedAccountUser(CreateProvisionedAccountCommand command) {
        return createKeycloakUser(buildProvisionedUserRequestBody(command));
    }

    static Map<String, Object> buildRegisterUserRequestBody(RegisterAccountCommand command) {
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("username", command.username());
        requestBody.put("email", command.email());
        requestBody.put("enabled", true);
        requestBody.put("emailVerified", false);
        requestBody.put("requiredActions", List.of("VERIFY_EMAIL"));
        requestBody.put("attributes", buildCreateUserAttributes(command.fullName(), false));
        requestBody.put("credentials", List.of(Map.of(
                "type", "password",
                "value", command.password(),
                "temporary", false
        )));
        putFullName(requestBody, command.fullName());
        return requestBody;
    }

    static Map<String, Object> buildProvisionedUserRequestBody(CreateProvisionedAccountCommand command) {
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("username", command.account().getUsername());
        requestBody.put("email", command.account().getEmail());
        requestBody.put("enabled", true);
        requestBody.put("emailVerified", true);
        requestBody.put("requiredActions", List.of("UPDATE_PASSWORD"));
        requestBody.put("attributes", buildCreateUserAttributes(command.fullName(), true));
        putFullName(requestBody, command.fullName());

        if (StringUtils.hasText(command.password())) {
            requestBody.put("credentials", List.of(Map.of(
                    "type", "password",
                    "value", command.password(),
                    "temporary", true
            )));
        } else {
            requestBody.put("credentials", new ArrayList<>());
        }

        return requestBody;
    }

    private static Map<String, List<String>> buildCreateUserAttributes(String fullName, boolean provisioned) {
        Map<String, List<String>> attributes = new HashMap<>();
        attributes.put("source", List.of("vehicle-management"));
        if (provisioned) {
            attributes.put("account_type", List.of("PROVISIONED"));
        }
        if (StringUtils.hasText(fullName)) {
            attributes.put("full_name", List.of(fullName));
        }
        return attributes;
    }

    private static void putFullName(Map<String, Object> requestBody, String fullName) {
        if (StringUtils.hasText(fullName)) {
            requestBody.put("firstName", fullName);
        }
    }

    @Override
    public void updateAccountIdAttribute(String keycloakUserId, UUID accountId) {
        try {
            KeycloakUserRepresentation currentUser = getUserRepresentation(keycloakUserId);
            if (currentUser == null || currentUser.username() == null || currentUser.username().isBlank()) {
                throw new BadRequestException("Keycloak user is missing username");
            }

            Map<String, List<String>> mergedAttributes = new HashMap<>();
            if (currentUser.attributes() != null) {
                mergedAttributes.putAll(currentUser.attributes());
            }
            mergedAttributes.put("account_id", List.of(accountId.toString()));
            mergedAttributes.putIfAbsent("source", List.of("vehicle-management"));

            updateUser(keycloakUserId, currentUser.enabled(), mergedAttributes);
        } catch (BadRequestException exception) {
            throw exception;
        } catch (HttpClientErrorException exception) {
            throw new BadRequestException("Failed to sync account_id to Keycloak");
        }
    }

    @Override
    public void updateUserEnabled(String keycloakUserId, boolean enabled) {
        updateUser(keycloakUserId, enabled, null);
    }

    @Override
    public void logoutUserSessions(String keycloakUserId) {
        if (!StringUtils.hasText(keycloakUserId)) {
            throw new BadRequestException("Keycloak user id is required");
        }
        try {
            restClient.post()
                    .uri(baseUrl + "/admin/realms/" + realm + "/users/{userId}/logout", keycloakUserId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + getAdminAccessToken())
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.Forbidden exception) {
            throw new AccessDeniedException(buildKeycloakAdminForbiddenMessage("logout user sessions"));
        } catch (HttpClientErrorException exception) {
            throw new BadRequestException(buildKeycloakClientErrorMessage(
                    "Failed to logout Keycloak user sessions",
                    exception
            ));
        }
    }

    private String createKeycloakUser(Map<String, Object> requestBody) {
        try {
            URI location = restClient.post()
                    .uri(baseUrl + "/admin/realms/" + realm + "/users")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + getAdminAccessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .toBodilessEntity()
                    .getHeaders()
                    .getLocation();

            if (location == null) {
                throw new ServiceUnavailableException("Dịch vụ đăng ký chưa xác nhận được tài khoản mới. Vui lòng thử lại sau.");
            }

            String path = location.getPath();
            return path.substring(path.lastIndexOf('/') + 1);
        } catch (HttpClientErrorException.Forbidden exception) {
            LOGGER.warn("Keycloak create user forbidden for client {}: {}", adminClientId, exception.getResponseBodyAsString());
            throw new ServiceUnavailableException("Dịch vụ đăng ký tài khoản đang gặp sự cố. Vui lòng thử lại sau.");
        } catch (HttpClientErrorException.Conflict exception) {
            LOGGER.warn("Keycloak create user conflict: {}", exception.getResponseBodyAsString());
            throw translateCreateUserError(exception);
        } catch (HttpClientErrorException exception) {
            LOGGER.warn("Keycloak create user failed with status {} and body {}", exception.getStatusCode().value(), exception.getResponseBodyAsString());
            throw translateCreateUserError(exception);
        } catch (RestClientException exception) {
            LOGGER.warn("Keycloak create user service unavailable", exception);
            throw new ServiceUnavailableException("Không thể kết nối dịch vụ đăng ký tài khoản. Vui lòng thử lại sau.");
        }
    }

    /** Convert provider errors to safe business messages, never expose the raw response. */
    static RuntimeException translateCreateUserError(HttpClientErrorException exception) {
        JsonNode error = null;
        try {
            error = ERROR_JSON.readTree(exception.getResponseBodyAsString());
        } catch (IOException ignored) {
            // Proxies can return HTML or an empty body instead of Keycloak JSON.
        }
        if (error != null && error.isArray()) error = error.path(0);
        String message = error == null ? "" : error.path("errorMessage").asText("");
        String providerCode = error == null ? "" : error.path("error").asText("");
        String field = error == null ? "" : error.path("field").asText("");
        if (exception.getStatusCode().value() == 409) {
            if ("User exists with same email".equalsIgnoreCase(message)) {
                return new ConflictException("Email này đã được sử dụng. Vui lòng dùng email khác hoặc đăng nhập.", "EMAIL_ALREADY_EXISTS", "email");
            }
            if ("User exists with same username".equalsIgnoreCase(message)) {
                return new ConflictException("Tên đăng nhập đã tồn tại. Vui lòng chọn tên khác.", "USERNAME_ALREADY_EXISTS", "username");
            }
            return new ConflictException("Email hoặc tên đăng nhập đã được sử dụng. Vui lòng kiểm tra lại.", "ACCOUNT_ALREADY_EXISTS", null);
        }
        if (exception.getStatusCode().value() != 400
                || "invalid_client".equals(providerCode) || "unauthorized_client".equals(providerCode)) {
            return new ServiceUnavailableException("Dịch vụ đăng ký tài khoản đang gặp sự cố. Vui lòng thử lại sau.");
        }
        if ("password".equals(field) || providerCode.startsWith("invalidPassword")
                || message.startsWith("Invalid password:") || "Password policy not met".equalsIgnoreCase(message)) {
            return new BadRequestException("Mật khẩu chưa đáp ứng chính sách bảo mật của hệ thống. Vui lòng chọn mật khẩu khác.", "PASSWORD_POLICY_VIOLATION", "password");
        }
        String inputMessage = switch (field) {
            case "email" -> "Địa chỉ email không hợp lệ. Vui lòng kiểm tra lại.";
            case "username" -> "Tên đăng nhập không hợp lệ. Vui lòng kiểm tra lại.";
            case "firstName", "lastName", "fullName" -> "Họ và tên không hợp lệ. Vui lòng kiểm tra lại.";
            default -> null;
        };
        if (inputMessage != null) {
            String formField = switch (field) {
                case "firstName", "lastName" -> "fullName";
                default -> field;
            };
            return new BadRequestException(inputMessage, "AUTH_INVALID_INPUT", formField);
        }
        return new BadRequestException("Thông tin đăng ký không được chấp nhận. Vui lòng kiểm tra lại tên đăng nhập, email và mật khẩu.", "REGISTRATION_REJECTED", null);
    }

    private void updateUser(String keycloakUserId, Boolean enabled, Map<String, List<String>> attributesOverride) {
        try {
            KeycloakUserRepresentation currentUser = getUserRepresentation(keycloakUserId);
            if (currentUser == null || currentUser.username() == null || currentUser.username().isBlank()) {
                throw new BadRequestException("Keycloak user is missing username");
            }

            Map<String, List<String>> mergedAttributes = attributesOverride;
            if (mergedAttributes == null) {
                mergedAttributes = new HashMap<>();
                if (currentUser.attributes() != null) {
                    mergedAttributes.putAll(currentUser.attributes());
                }
                mergedAttributes.putIfAbsent("source", List.of("vehicle-management"));
            }

            restClient.put()
                    .uri(baseUrl + "/admin/realms/" + realm + "/users/" + keycloakUserId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + getAdminAccessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new KeycloakUserUpdateRequest(
                            currentUser.username(),
                            currentUser.email(),
                            enabled,
                            currentUser.emailVerified(),
                            currentUser.firstName(),
                            currentUser.lastName(),
                            currentUser.requiredActions(),
                            mergedAttributes
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (BadRequestException exception) {
            throw exception;
        } catch (HttpClientErrorException exception) {
            throw new BadRequestException("Failed to update Keycloak user");
        }
    }

    @Override
    public void sendVerifyEmail(String keycloakUserId) {
        try {
            restClient.put()
                    .uri(buildSendVerifyEmailUri(keycloakUserId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + getAdminAccessToken())
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException exception) {
            String errorBody = exception.getResponseBodyAsString();
            if (errorBody == null || errorBody.isBlank()) {
                throw new BadRequestException("Failed to trigger Keycloak verify email");
            }
            throw new BadRequestException("Failed to trigger Keycloak verify email: " + errorBody);
        }
    }

    @Override
    public void sendUpdatePasswordEmail(String keycloakUserId) {
        executeActionsEmail(keycloakUserId, List.of("UPDATE_PASSWORD"));
    }

    @Override
    public boolean isEmailVerified(String keycloakUserId) {
        try {
            KeycloakUserResponse user = restClient.get()
                    .uri(baseUrl + "/admin/realms/" + realm + "/users/" + keycloakUserId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + getAdminAccessToken())
                    .retrieve()
                    .body(KeycloakUserResponse.class);
            return user != null && Boolean.TRUE.equals(user.emailVerified());
        } catch (HttpClientErrorException.NotFound exception) {
            return false;
        } catch (HttpClientErrorException exception) {
            throw new BadRequestException("Failed to read Keycloak user verification state");
        }
    }

    @Override
    public List<FederatedIdentityInfo> findFederatedIdentities(String keycloakUserId) {
        try {
            FederatedIdentityInfo[] identities = restClient.get()
                    .uri(baseUrl + "/admin/realms/" + realm + "/users/" + keycloakUserId + "/federated-identity")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + getAdminAccessToken())
                    .retrieve()
                    .body(FederatedIdentityInfo[].class);
            return identities == null ? List.of() : List.of(identities);
        } catch (HttpClientErrorException.NotFound exception) {
            return List.of();
        } catch (HttpClientErrorException exception) {
            throw new BadRequestException("Failed to read Keycloak federated identities");
        }
    }

    @Override
    public void deleteUser(String keycloakUserId) {
        if (!StringUtils.hasText(keycloakUserId)) {
            return;
        }
        try {
            restClient.delete()
                    .uri(baseUrl + "/admin/realms/" + realm + "/users/" + keycloakUserId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + getAdminAccessToken())
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ignored) {
            // Idempotent retry: the external identity was already removed.
        } catch (HttpClientErrorException.Forbidden exception) {
            throw new AccessDeniedException(buildKeycloakAdminForbiddenMessage("delete users"));
        } catch (HttpClientErrorException exception) {
            throw new BadRequestException(buildKeycloakClientErrorMessage("Failed to delete Keycloak user", exception));
        }
    }

    private void executeActionsEmail(String keycloakUserId, List<String> actions) {
        try {
            restClient.put()
                    .uri(buildExecuteActionsEmailUri(keycloakUserId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + getAdminAccessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(actions)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpServerErrorException exception) {
            LOGGER.error(
                    "Keycloak could not send account action email. Configure the realm SMTP settings. Status: {}, body: {}",
                    exception.getStatusCode().value(),
                    exception.getResponseBodyAsString()
            );
            throw new BadRequestException("Keycloak could not send password setup email. Configure Keycloak SMTP settings.");
        } catch (HttpClientErrorException exception) {
            String errorBody = exception.getResponseBodyAsString();
            if (errorBody == null || errorBody.isBlank()) {
                throw new BadRequestException("Failed to trigger Keycloak email action");
            }
            throw new BadRequestException("Failed to trigger Keycloak email action: " + errorBody);
        }
    }

    private URI buildExecuteActionsEmailUri(String keycloakUserId) {
        UriComponentsBuilder uriBuilder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .path("/admin/realms/{realm}/users/{keycloakUserId}/execute-actions-email")
                .queryParam("client_id", frontendClientId);

        if (StringUtils.hasText(postActionRedirectUri)) {
            uriBuilder.queryParam("redirect_uri", postActionRedirectUri);
        }

        return uriBuilder.buildAndExpand(realm, keycloakUserId).toUri();
    }

    private URI buildSendVerifyEmailUri(String keycloakUserId) {
        UriComponentsBuilder uriBuilder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .path("/admin/realms/{realm}/users/{keycloakUserId}/send-verify-email")
                .queryParam("client_id", frontendClientId);

        if (StringUtils.hasText(postActionRedirectUri)) {
            uriBuilder.queryParam("redirect_uri", postActionRedirectUri);
        }

        return uriBuilder.buildAndExpand(realm, keycloakUserId).toUri();
    }

    private String getAdminAccessToken() {
        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("grant_type", "client_credentials");
        formData.add("client_id", adminClientId);
        formData.add("client_secret", adminClientSecret);

        KeycloakTokenResponse tokenResponse = restClient.post()
                .uri(baseUrl + "/realms/" + realm + "/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(formData)
                .retrieve()
                .body(KeycloakTokenResponse.class);

        if (tokenResponse == null || tokenResponse.accessToken() == null || tokenResponse.accessToken().isBlank()) {
            throw new ServiceUnavailableException("Dịch vụ tài khoản chưa sẵn sàng. Vui lòng thử lại sau.");
        }

        return tokenResponse.accessToken();
    }

    private KeycloakUserRepresentation getUserRepresentation(String keycloakUserId) {
        try {
            return restClient.get()
                    .uri(baseUrl + "/admin/realms/" + realm + "/users/" + keycloakUserId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + getAdminAccessToken())
                    .retrieve()
                    .body(KeycloakUserRepresentation.class);
        } catch (HttpClientErrorException exception) {
            throw new BadRequestException("Failed to read Keycloak user profile before update");
        }
    }

    static String buildKeycloakClientErrorMessage(String message, HttpClientErrorException exception) {
        String responseBody = exception.getResponseBodyAsString();
        if (responseBody == null || responseBody.isBlank()) {
            return message + " (Keycloak status: " + exception.getStatusCode().value() + ")";
        }
        return message + ": " + responseBody;
    }

    String buildKeycloakAdminForbiddenMessage(String action) {
        return "Keycloak admin client '" + adminClientId
                + "' does not have permission to " + action
                + ". Check Service account roles in realm-management, especially manage-users, view-users, and query-users.";
    }

    private record KeycloakTokenResponse(
            @com.fasterxml.jackson.annotation.JsonProperty("access_token")
            String accessToken
    ) {
    }

    private record KeycloakUserResponse(
            Boolean emailVerified
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record KeycloakUserRepresentation(
            String username,
            String email,
            Boolean enabled,
            Boolean emailVerified,
            String firstName,
            String lastName,
            List<String> requiredActions,
            Map<String, List<String>> attributes
    ) {
    }

    private record KeycloakUserUpdateRequest(
            String username,
            String email,
            Boolean enabled,
            Boolean emailVerified,
            String firstName,
            String lastName,
            List<String> requiredActions,
            Map<String, List<String>> attributes
    ) {
    }
}
