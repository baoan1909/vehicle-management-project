package com.ban.vehicle_management.application.iam.account.usecase;

import org.springframework.transaction.annotation.Isolation;
import com.ban.vehicle_management.domain.operations.approvalrequest.policy.OnboardingProfileReviewPolicy;
import com.ban.vehicle_management.application.iam.account.mapper.AccountProfileResultMapper;
import com.ban.vehicle_management.application.iam.account.model.command.CompleteAccountProfileCommand;
import com.ban.vehicle_management.application.iam.account.model.command.UpdateAccountProfileCommand;
import com.ban.vehicle_management.application.iam.account.model.result.AccountProfileStatusResult;
import com.ban.vehicle_management.application.iam.account.port.in.AccountProfilePortIn;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.account.port.out.AccountProfilePortOut;
import com.ban.vehicle_management.application.iam.account.port.out.IdentityProviderAdminPortOut;
import com.ban.vehicle_management.application.iam.partnerregistration.model.command.CompletePartnerProfileCommand;
import com.ban.vehicle_management.application.iam.partnerregistration.port.in.PartnerRegistrationPortIn;
import com.ban.vehicle_management.application.iam.partnerregistration.port.out.PartnerRegistrationPortOut;
import com.ban.vehicle_management.application.operations.approvalrequest.authorization.CustomerOnboardingApprovalAccessGuard;
import com.ban.vehicle_management.application.operations.approvalrequest.authorization.InternalEmployeeApprovalAccessGuard;
import com.ban.vehicle_management.application.operations.approvalrequest.authorization.SystemAdminApprovalAccessGuard;
import com.ban.vehicle_management.application.operations.approvalrequest.port.in.CustomerOnboardingApprovalPortIn;
import com.ban.vehicle_management.application.operations.approvalrequest.port.out.CustomerOnboardingApprovalPortOut;
import com.ban.vehicle_management.application.operations.approvalrequest.port.out.InternalEmployeeApprovalPortOut;
import com.ban.vehicle_management.application.operations.approvalrequest.port.out.SystemAdminApprovalPortOut;
import com.ban.vehicle_management.application.notification.notification.model.SendNotificationCommand;
import com.ban.vehicle_management.application.notification.notification.port.in.NotificationPortIn;
import com.ban.vehicle_management.application.operations.approvalrequest.usecase.ApprovalNotificationSupport;
import com.ban.vehicle_management.application.people.userprofile.port.in.UserProfileAvatarPortIn;
import com.ban.vehicle_management.domain.iam.account.model.Account;
import com.ban.vehicle_management.domain.iam.account.model.AccountProfileState;
import com.ban.vehicle_management.domain.iam.account.policy.AccountOnboardingPolicy;
import com.ban.vehicle_management.domain.iam.account.policy.AccountProfilePolicy;
import com.ban.vehicle_management.domain.iam.partnerregistration.policy.PartnerApprovalValidator;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.domain.operations.approvalrequest.policy.ApprovalRequestPolicy;
import com.ban.vehicle_management.domain.people.customer.model.Customer;
import com.ban.vehicle_management.domain.people.employee.model.Employee;
import com.ban.vehicle_management.domain.people.employee.policy.EmployeePolicy;
import com.ban.vehicle_management.domain.people.userprofile.model.UserProfile;
import com.ban.vehicle_management.domain.shared.address.VietnamAddress;
import com.ban.vehicle_management.shared.enumeration.iam.AdminProvisionableAccountRoleCode;
import com.ban.vehicle_management.shared.enumeration.people.CustomerApprovalStatus;
import com.ban.vehicle_management.shared.enumeration.people.CustomerStatus;
import com.ban.vehicle_management.shared.enumeration.people.CustomerType;
import com.ban.vehicle_management.shared.enumeration.people.EmployeeStatus;
import com.ban.vehicle_management.shared.enumeration.people.UserProfileStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.IdentifierGenerationUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AccountProfileUseCaseImpl implements AccountProfilePortIn {
    private static final com.ban.vehicle_management.application.iam.account.mapper.AccountTransferMapper GENERATED_TRANSFERS = org.mapstruct.factory.Mappers.getMapper(com.ban.vehicle_management.application.iam.account.mapper.AccountTransferMapper.class);


    private final CurrentAccountPortIn currentAccountPortIn;
    private final AccountProfilePortOut accountProfilePortOut;
    private final CustomerOnboardingApprovalPortOut customerOnboardingApprovalPortOut;
    private final CustomerOnboardingApprovalPortIn customerOnboardingApprovalPortIn;
    private final InternalEmployeeApprovalPortOut internalEmployeeApprovalPortOut;
    private final SystemAdminApprovalPortOut systemAdminApprovalPortOut;
    private final PartnerRegistrationPortOut partnerRegistrationPortOut;
    private final PartnerRegistrationPortIn partnerRegistrationPortIn;
    private final IdentityProviderAdminPortOut identityProviderAdminPortOut;
    private final UserProfileAvatarPortIn userProfileAvatarPortIn;
    private final AccountProfileResultMapper accountProfileResultMapper;
    private final NotificationPortIn notificationPortIn;
    private final AccountProfilePolicy accountProfilePolicy;
    private final AccountOnboardingPolicy accountOnboardingPolicy;
    private final EmployeePolicy employeePolicy = new EmployeePolicy();
    private final ApprovalRequestPolicy approvalRequestPolicy = new ApprovalRequestPolicy();

    public AccountProfileUseCaseImpl(
            CurrentAccountPortIn currentAccountPortIn,
            AccountProfilePortOut accountProfilePortOut,
            CustomerOnboardingApprovalPortOut customerOnboardingApprovalPortOut,
            CustomerOnboardingApprovalPortIn customerOnboardingApprovalPortIn,
            InternalEmployeeApprovalPortOut internalEmployeeApprovalPortOut,
            SystemAdminApprovalPortOut systemAdminApprovalPortOut,
            PartnerRegistrationPortOut partnerRegistrationPortOut,
            PartnerRegistrationPortIn partnerRegistrationPortIn,
            IdentityProviderAdminPortOut identityProviderAdminPortOut,
            UserProfileAvatarPortIn userProfileAvatarPortIn,
            AccountProfileResultMapper accountProfileResultMapper,
            NotificationPortIn notificationPortIn,
            AccountProfilePolicy accountProfilePolicy,
            AccountOnboardingPolicy accountOnboardingPolicy
    ) {
        this.currentAccountPortIn = currentAccountPortIn;
        this.accountProfilePortOut = accountProfilePortOut;
        this.customerOnboardingApprovalPortOut = customerOnboardingApprovalPortOut;
        this.customerOnboardingApprovalPortIn = customerOnboardingApprovalPortIn;
        this.internalEmployeeApprovalPortOut = internalEmployeeApprovalPortOut;
        this.systemAdminApprovalPortOut = systemAdminApprovalPortOut;
        this.partnerRegistrationPortOut = partnerRegistrationPortOut;
        this.partnerRegistrationPortIn = partnerRegistrationPortIn;
        this.identityProviderAdminPortOut = identityProviderAdminPortOut;
        this.userProfileAvatarPortIn = userProfileAvatarPortIn;
        this.accountProfileResultMapper = accountProfileResultMapper;
        this.notificationPortIn = notificationPortIn;
        this.accountProfilePolicy = accountProfilePolicy;
        this.accountOnboardingPolicy = accountOnboardingPolicy;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AccountProfileStatusResult getMyProfile() {
        UUID accountId = currentAccountPortIn.getCurrentAccountIdOrThrow();
        AccountProfileState state = accountProfilePortOut.findProfileStateByAccountId(accountId)
                .orElseThrow(() -> new NotFoundException("Current account does not exist"));

        return toStatusResult(state, isOnboardingRequired(state));
    }

    @Override
    @Transactional
    public AccountProfileStatusResult completeMyProfile(CompleteAccountProfileCommand command) {
        UUID accountId = currentAccountPortIn.getCurrentAccountIdOrThrow();
        AccountProfileState state = accountProfilePortOut.findProfileStateByAccountId(accountId)
                .orElseThrow(() -> new NotFoundException("Current account does not exist"));

        if (!isOnboardingRequired(state)) {
            throw new ConflictException("Onboarding is already completed");
        }

        CompleteAccountProfileCommand normalizedCommand = normalizeCompleteCommand(command);
        accountProfilePolicy.ensureUniqueForComplete(
                profileFieldExistsForComplete(
                        state.userProfileId(),
                        normalizedCommand.phoneNumber(),
                        true
                ),
                normalizedCommand.identifyCard() != null
                        && profileFieldExistsForComplete(
                        state.userProfileId(),
                        normalizedCommand.identifyCard(),
                        false
                )
        );

        AdminProvisionableAccountRoleCode roleCode = accountOnboardingPolicy.requireSupportedOnboardingRole(
                state.roleCode()
        );
        UUID userProfileId = state.userProfileId() == null ? UUID.randomUUID() : state.userProfileId();
        UserProfile userProfile = buildOnboardingUserProfile(userProfileId, normalizedCommand);
        if (AdminProvisionableAccountRoleCode.CUSTOMER.equals(roleCode)) {
            accountProfilePolicy.validateRequiredCustomerProfileFields(userProfile);
        }

        Employee employee = null;
        Customer customer = null;
        Account updatedAccount;
        if (accountOnboardingPolicy.requiresEmployeeRecord(roleCode)) {
            employee = buildOnboardingEmployee(userProfileId, roleCode);
            updatedAccount = accountProfilePortOut.completeInternalProfile(accountId, userProfile, employee);
            ApprovalRequest approvalRequest = buildInternalEmployeeApprovalRequest(employee.getEmployeeId(), accountId);
            internalEmployeeApprovalPortOut.saveInternalEmployeeApprovalRequest(approvalRequest);
            notifyApprovalSubmitted(updatedAccount, approvalRequest, "Hồ sơ nhân sự đã gửi duyệt", "/admin/profile");
            if (AdminProvisionableAccountRoleCode.PARKING_MANAGER.equals(roleCode)) {
                notifyParkingManagerCreator(updatedAccount.getCreatedBy(), approvalRequest, "Có hồ sơ Parking Manager cần duyệt");
            } else {
                notifyApprovalReviewers(approvalRequest, roleCode.name(), "Có hồ sơ nhân sự cần duyệt");
            }
        } else if (AdminProvisionableAccountRoleCode.CUSTOMER.equals(roleCode)) {
            customer = buildOnboardingCustomer(userProfileId);
            updatedAccount = accountProfilePortOut.completeProfile(accountId, userProfile, customer);
            ApprovalRequest approvalRequest = buildCustomerOnboardingApprovalRequest(customer.getCustomerId(), accountId);
            customerOnboardingApprovalPortOut.saveCustomerOnboardingApprovalRequest(approvalRequest);
            boolean automaticallyApproved = customerOnboardingApprovalPortIn
                    .tryAutoApproveCustomerOnboardingApproval(approvalRequest.getApprovalRequestId())
                    .isPresent();
            if (!automaticallyApproved) {
                notifyApprovalSubmitted(updatedAccount, approvalRequest, "Hồ sơ khách hàng đã gửi duyệt", "/customer/profile");
                notifyApprovalReviewers(approvalRequest, null, "Có hồ sơ khách hàng cần duyệt");
            }
        } else if (AdminProvisionableAccountRoleCode.PARTNER_ADMIN.equals(roleCode)) {
            return completePartnerOnboarding(accountId, normalizedCommand);
        } else {
            updatedAccount = accountProfilePortOut.completeProfileOnly(accountId, userProfile);
            if (accountOnboardingPolicy.shouldCreateSystemAdminApproval(state)) {
                ApprovalRequest approvalRequest = buildSystemAdminApprovalRequest(accountId, accountId);
                systemAdminApprovalPortOut.saveSystemAdminApprovalRequest(approvalRequest);
                notifyApprovalSubmitted(updatedAccount, approvalRequest, "Hồ sơ quản trị hệ thống đã gửi duyệt", "/admin/profile");
                notifyApprovalReviewers(approvalRequest, null, "Có hồ sơ quản trị hệ thống cần duyệt");
            }
        }

        AccountProfileState refreshedState = accountProfilePortOut.findProfileStateByAccountId(updatedAccount.getAccountId())
                .orElse(null);
        if (refreshedState != null) {
            return toStatusResult(refreshedState, isOnboardingRequired(refreshedState));
        }

        return resolvePublicAvatarUrl(accountProfileResultMapper.toStatusResult(
                updatedAccount,
                userProfile,
                employee,
                customer,
                userProfileId,
                employee == null ? null : employee.getEmployeeId(),
                customer == null ? null : customer.getCustomerId()
        ));
    }

    @Override
    @Transactional
    public AccountProfileStatusResult updateMyProfile(UpdateAccountProfileCommand command) {
        requireField(command, "command");
        UUID accountId = currentAccountPortIn.getCurrentAccountIdOrThrow();
        var pendingApproval = accountProfilePortOut.findPendingOnboardingForUpdate(accountId);
        if (pendingApproval.isPresent()) {
            ApprovalRequest pending = pendingApproval.get();
            if (command.approvalRequestId() != null && !command.approvalRequestId().equals(pending.getApprovalRequestId())) {
                throw new ConflictException("Phiếu chờ duyệt đã thay đổi. Vui lòng tải lại hồ sơ.");
            }
            OnboardingProfileReviewPolicy
                    .requireCurrent(pending, command.expectedReviewRevision());
        } else if (command.approvalRequestId() != null || command.expectedReviewRevision() != null) {
            throw new ConflictException("Hồ sơ không còn chờ duyệt. Vui lòng tải lại.");
        }
        AccountProfileState state = accountProfilePortOut.findProfileStateByAccountId(accountId)
                .orElseThrow(() -> new NotFoundException("Current account does not exist"));

        if (state.userProfileId() == null) {
            throw new ConflictException("Profile is not ready. Complete onboarding first.");
        }

        requireField(command, "command");
        accountProfilePolicy.ensurePatchHasAtLeastOneField(
                command.fullName(),
                command.phoneNumber(),
                command.dateOfBirth(),
                command.gender(),
                command.structuredAddress(),
                command.identifyCard(),
                command.organizationCode(),
                command.organizationName(),
                command.organizationAddress()
        );
        UpdateAccountProfileCommand normalizedCommand = normalizeUpdateCommand(command);
        UserProfile updatedProfile = accountProfileResultMapper.mergeProfile(state, normalizedCommand);
        if (AdminProvisionableAccountRoleCode.CUSTOMER.name().equals(state.roleCode())) {
            accountProfilePolicy.validateRequiredCustomerProfileFields(updatedProfile);
        } else {
            accountProfilePolicy.validateRequiredProfileFields(updatedProfile);
        }
        if (AdminProvisionableAccountRoleCode.PARTNER_ADMIN.name().equals(state.roleCode())
                && (pendingApproval.isPresent() || "REJECTED".equals(state.partnerApprovalStatus()))) {
            boolean hasOrganizationAddress = normalizedCommand.organizationAddress() != null
                    || (org.springframework.util.StringUtils.hasText(state.organizationProvinceCode())
                    && org.springframework.util.StringUtils.hasText(state.organizationWardCode())
                    && org.springframework.util.StringUtils.hasText(state.organizationAddressDetail()));
            PartnerApprovalValidator.validateRequiredProfile(updatedProfile,
                    normalizedCommand.organizationCode() != null ? normalizedCommand.organizationCode() : state.organizationCode(),
                    normalizedCommand.organizationName() != null ? normalizedCommand.organizationName() : state.organizationName(),
                    hasOrganizationAddress);
        }
        accountProfilePolicy.ensureUniqueForUpdate(
                updatedProfile.getPhoneNumber() != null
                        && accountProfilePortOut.existsByPhoneNumberAndUserProfileIdNot(
                        updatedProfile.getPhoneNumber(),
                        state.userProfileId()
                ),
                updatedProfile.getIdentifyCard() != null
                        && accountProfilePortOut.existsByIdentifyCardAndUserProfileIdNot(
                        updatedProfile.getIdentifyCard(),
                        state.userProfileId()
                )
        );

        AccountProfileState updatedState = accountProfilePortOut.updateProfile(accountId, updatedProfile);
        boolean organizationUpdated = updatePartnerOrganizationIfPresent(accountId, updatedState, normalizedCommand,
                command.approvalRequestId() != null);
        if (organizationUpdated) {
            updatedState = accountProfilePortOut.findProfileStateByAccountId(accountId).orElse(updatedState);
        }
        if (pendingApproval.isPresent() && (organizationUpdated || !state.equals(updatedState))) {
            // Partner organization changes share requestData; reload before merging revision metadata.
            var refreshedPending = accountProfilePortOut.findPendingOnboardingForUpdate(accountId);
            if (refreshedPending.isPresent()) {
                ApprovalRequest pending = refreshedPending.get();
                OnboardingProfileReviewPolicy
                        .recordUpdate(pending, java.time.Instant.now());
                accountProfilePortOut.savePendingOnboarding(pending);
            } else if (command.approvalRequestId() != null) {
                throw new ConflictException("Hồ sơ không còn chờ duyệt. Vui lòng tải lại.");
            }
        }
        return toStatusResult(updatedState, isOnboardingRequired(updatedState));
    }

    private boolean updatePartnerOrganizationIfPresent(
            UUID accountId,
            AccountProfileState state,
            UpdateAccountProfileCommand normalizedCommand,
            boolean keepPending
    ) {
        if (!AdminProvisionableAccountRoleCode.PARTNER_ADMIN.name().equals(state.roleCode())) {
            return false;
        }
        if (normalizedCommand.organizationCode() == null
                && normalizedCommand.organizationName() == null
                && normalizedCommand.organizationAddress() == null) {
            return false;
        }
        return partnerRegistrationPortOut.findLatestByApplicantAccountId(accountId).map(approval -> {
            if (!ApprovalRequestStatus.PENDING.equals(approval.getStatus())
                    && !ApprovalRequestStatus.REJECTED.equals(approval.getStatus())) {
                return false;
            }
            Map<String, String> requestData = new HashMap<>(approval.getRequestData());
            if (normalizedCommand.organizationCode() != null
                    && !normalizedCommand.organizationCode().equals(requestData.get("organizationCode"))) {
                throw new ConflictException("Organization code cannot be changed after registration");
            }
            putIfPresent(requestData, "organizationName", normalizedCommand.organizationName());
            if (normalizedCommand.organizationAddress() != null) {
                VietnamAddress orgAddr = normalizedCommand.organizationAddress();
                requestData.put("organizationAddressDetail", orgAddr.getAddressDetail());
                requestData.put("organizationProvinceCode", orgAddr.getProvinceCode());
                requestData.put("organizationWardCode", orgAddr.getWardCode());
                if (orgAddr.getDistrictCode() != null) {
                    requestData.put("organizationDistrictCode", orgAddr.getDistrictCode());
                } else {
                    requestData.remove("organizationDistrictCode");
                }
                requestData.put("organizationAddressDisplay", orgAddr.getAddressDisplay());
            }
            if (Objects.equals(approval.getRequestData(), requestData)) return false;
            approval.setRequestData(Map.copyOf(requestData));
            partnerRegistrationPortOut.save(approval);
            if (!keepPending) {
                partnerRegistrationPortIn.tryAutoApproveRegistration(approval.getApprovalRequestId());
            }
            return true;
        }).orElse(false);
    }

    private void putIfPresent(Map<String, String> requestData, String key, String value) {
        if (value != null) {
            requestData.put(key, value);
        }
    }

    @Override
    @Transactional
    public AccountProfileStatusResult uploadMyAvatar(MultipartFile file) {
        UUID accountId = currentAccountPortIn.getCurrentAccountIdOrThrow();
        AccountProfileState state = accountProfilePortOut.findProfileStateByAccountId(accountId)
                .orElseThrow(() -> new NotFoundException("Current account does not exist"));

        if (state.userProfileId() == null) {
            throw new ConflictException("Profile is not ready. Complete onboarding first.");
        }

        userProfileAvatarPortIn.uploadAvatar(state.userProfileId(), file, accountId);
        AccountProfileState updatedState = reloadProfileState(accountId);
        return toStatusResult(updatedState, isOnboardingRequired(updatedState));
    }

    @Override
    @Transactional
    public AccountProfileStatusResult deleteMyAvatar() {
        UUID accountId = currentAccountPortIn.getCurrentAccountIdOrThrow();
        AccountProfileState state = accountProfilePortOut.findProfileStateByAccountId(accountId)
                .orElseThrow(() -> new NotFoundException("Current account does not exist"));

        if (state.userProfileId() == null) {
            throw new ConflictException("Profile is not ready. Complete onboarding first.");
        }

        userProfileAvatarPortIn.deleteAvatar(state.userProfileId());
        AccountProfileState updatedState = reloadProfileState(accountId);
        return toStatusResult(updatedState, isOnboardingRequired(updatedState));
    }

    private UserProfile buildOnboardingUserProfile(UUID userProfileId, CompleteAccountProfileCommand command) {
        UserProfile userProfile = new UserProfile();
        userProfile.setUserProfileId(userProfileId);
        GENERATED_TRANSFERS.applyUserProfileTransfer3(java.util.Objects.requireNonNull(command), userProfile);
        userProfile.setAvatarUrl(null);
        userProfile.setStatus(UserProfileStatus.ACTIVE);
        return userProfile;
    }

    private Employee buildOnboardingEmployee(UUID userProfileId, AdminProvisionableAccountRoleCode roleCode) {
        UUID employeeId = UUID.randomUUID();
        Employee employee = new Employee();
        employee.setEmployeeId(employeeId);
        employee.setUserProfileId(userProfileId);
        employee.setEmployeeCode(IdentifierGenerationUtils.generateEmployeeCode(employeeId));
        employee.setJobTitle(accountOnboardingPolicy.defaultJobTitle(roleCode));
        employee.setStatus(EmployeeStatus.INACTIVE);
        employeePolicy.initialize(employee);
        return employee;
    }

    private AccountProfileStatusResult completePartnerOnboarding(UUID accountId, CompleteAccountProfileCommand normalizedCommand) {
        partnerRegistrationPortIn.completeMyProfile(new CompletePartnerProfileCommand(
                normalizedCommand.fullName(),
                normalizedCommand.dateOfBirth(),
                normalizedCommand.gender(),
                normalizedCommand.phoneNumber(),
                normalizedCommand.identifyCard(),
                normalizedCommand.structuredAddress(),
                normalizedCommand.organizationCode(),
                normalizedCommand.organizationName(),
                normalizedCommand.organizationAddress()
        ));
        AccountProfileState refreshedState = accountProfilePortOut.findProfileStateByAccountId(accountId)
                .orElseThrow(() -> new NotFoundException("Current account does not exist"));
        return toStatusResult(refreshedState, isOnboardingRequired(refreshedState));
    }

    private Customer buildOnboardingCustomer(UUID userProfileId) {
        UUID customerId = UUID.randomUUID();
        Customer customer = new Customer();
        customer.setCustomerId(customerId);
        customer.setUserProfileId(userProfileId);
        customer.setCustomerType(CustomerType.REGISTERED);
        customer.setStatus(CustomerStatus.INACTIVE);
        customer.setApprovalStatus(CustomerApprovalStatus.PENDING);
        return customer;
    }

    private CompleteAccountProfileCommand normalizeCompleteCommand(CompleteAccountProfileCommand command) {
        requireField(command, "command");
        VietnamAddress structuredAddress = accountProfilePolicy.validateStructuredAddress(command.structuredAddress());
        VietnamAddress organizationAddress = accountProfilePolicy.validateStructuredAddress(command.organizationAddress());
        return new CompleteAccountProfileCommand(
                accountProfilePolicy.normalizeRequiredFullName(command.fullName()),
                accountProfilePolicy.normalizeRequiredPhoneNumber(command.phoneNumber()),
                command.dateOfBirth(),
                accountProfilePolicy.normalizeNullableGender(command.gender()),
                accountProfilePolicy.normalizeNullableIdentifyCard(command.identifyCard()),
                null,
                structuredAddress,
                accountProfilePolicy.normalizeNullableOrganizationCode(command.organizationCode()),
                accountProfilePolicy.normalizeNullableOrganizationName(command.organizationName()),
                organizationAddress
        );
    }

    private UpdateAccountProfileCommand normalizeUpdateCommand(UpdateAccountProfileCommand command) {
        VietnamAddress structuredAddress = accountProfilePolicy.validateStructuredAddress(command.structuredAddress());
        VietnamAddress organizationAddress = accountProfilePolicy.validateStructuredAddress(command.organizationAddress());
        return new UpdateAccountProfileCommand(
                accountProfilePolicy.normalizeNullableFullName(command.fullName()),
                accountProfilePolicy.normalizeNullablePhoneNumber(command.phoneNumber()),
                command.dateOfBirth(),
                accountProfilePolicy.normalizeNullableGender(command.gender()),
                accountProfilePolicy.normalizeNullableIdentifyCard(command.identifyCard()),
                null,
                structuredAddress,
                accountProfilePolicy.normalizeNullableOrganizationCode(command.organizationCode()),
                accountProfilePolicy.normalizeNullableOrganizationName(command.organizationName()),
                organizationAddress
        );
    }

    private boolean isOnboardingRequired(AccountProfileState state) {
        boolean latestSystemAdminApprovalRequestExists = false;
        if (accountOnboardingPolicy.needsSystemAdminApprovalLookup(state)) {
            latestSystemAdminApprovalRequestExists = systemAdminApprovalPortOut
                    .findLatestSystemAdminApprovalRequest(state.accountId())
                    .isPresent();
        }
        if (accountOnboardingPolicy.needsPartnerApprovalLookup(state)) {
            boolean partnerApproved = partnerRegistrationPortOut.findLatestByApplicantAccountId(state.accountId())
                    .map(approval -> ApprovalRequestStatus.APPROVED.equals(approval.getStatus()))
                    .orElse(false);
            return accountOnboardingPolicy.isPartnerOnboardingRequired(state, partnerApproved);
        }
        return accountOnboardingPolicy.isOnboardingRequired(state, latestSystemAdminApprovalRequestExists);
    }

    private boolean profileFieldExistsForComplete(UUID userProfileId, String value, boolean phoneNumber) {
        if (userProfileId == null) {
            return phoneNumber
                    ? accountProfilePortOut.existsByPhoneNumber(value)
                    : accountProfilePortOut.existsByIdentifyCard(value);
        }
        return phoneNumber
                ? accountProfilePortOut.existsByPhoneNumberAndUserProfileIdNot(value, userProfileId)
                : accountProfilePortOut.existsByIdentifyCardAndUserProfileIdNot(value, userProfileId);
    }

    private ApprovalRequest buildInternalEmployeeApprovalRequest(UUID employeeId, UUID requestedBy) {
        ApprovalRequest approvalRequest = new ApprovalRequest();
        approvalRequest.setApprovalRequestId(UUID.randomUUID());
        approvalRequest.setRequestType(InternalEmployeeApprovalAccessGuard.REQUEST_TYPE);
        approvalRequest.setTargetSchema(InternalEmployeeApprovalAccessGuard.TARGET_SCHEMA);
        approvalRequest.setTargetTable(InternalEmployeeApprovalAccessGuard.TARGET_TABLE);
        approvalRequest.setTargetId(employeeId);
        approvalRequest.setRequestedBy(requestedBy);
        approvalRequest.setStatus(ApprovalRequestStatus.PENDING);
        approvalRequestPolicy.initialize(approvalRequest);
        return approvalRequest;
    }

    private ApprovalRequest buildCustomerOnboardingApprovalRequest(UUID customerId, UUID requestedBy) {
        ApprovalRequest approvalRequest = new ApprovalRequest();
        approvalRequest.setApprovalRequestId(UUID.randomUUID());
        approvalRequest.setRequestType(CustomerOnboardingApprovalAccessGuard.REQUEST_TYPE);
        approvalRequest.setTargetSchema(CustomerOnboardingApprovalAccessGuard.TARGET_SCHEMA);
        approvalRequest.setTargetTable(CustomerOnboardingApprovalAccessGuard.TARGET_TABLE);
        approvalRequest.setTargetId(customerId);
        approvalRequest.setRequestedBy(requestedBy);
        approvalRequest.setStatus(ApprovalRequestStatus.PENDING);
        approvalRequestPolicy.initialize(approvalRequest);
        return approvalRequest;
    }

    private ApprovalRequest buildSystemAdminApprovalRequest(UUID accountId, UUID requestedBy) {
        ApprovalRequest approvalRequest = new ApprovalRequest();
        approvalRequest.setApprovalRequestId(UUID.randomUUID());
        approvalRequest.setRequestType(SystemAdminApprovalAccessGuard.REQUEST_TYPE);
        approvalRequest.setTargetSchema(SystemAdminApprovalAccessGuard.TARGET_SCHEMA);
        approvalRequest.setTargetTable(SystemAdminApprovalAccessGuard.TARGET_TABLE);
        approvalRequest.setTargetId(accountId);
        approvalRequest.setRequestedBy(requestedBy);
        approvalRequest.setStatus(ApprovalRequestStatus.PENDING);
        approvalRequestPolicy.initialize(approvalRequest);
        return approvalRequest;
    }

    private AccountProfileStatusResult toStatusResult(AccountProfileState state, boolean onboardingRequired) {
        AccountProfileStatusResult result = withEmailVerified(
                resolvePublicAvatarUrl(accountProfileResultMapper.toStatusResult(state, onboardingRequired)), state);
        if (result == null) return null;
        var pending = accountProfilePortOut.findPendingOnboarding(state.accountId());
        if (pending.isEmpty()) return result;
        return new AccountProfileStatusResult(result.onboardingRequired(), result.account(), result.profile(),
                result.employee(), result.customer(), result.partnerApplication(), result.organization(),
                pending.map(request -> new AccountProfileStatusResult.PendingReviewInfoResult(
                        request.getApprovalRequestId(),
                        OnboardingProfileReviewPolicy.revision(request.getRequestData())))
                        .orElse(null));
    }

    private AccountProfileStatusResult withEmailVerified(AccountProfileStatusResult result, AccountProfileState state) {
        if (result == null
                || result.account() == null
                || !AdminProvisionableAccountRoleCode.PARTNER_ADMIN.name().equals(state.roleCode())
                || state.keycloakUserId() == null
                || state.keycloakUserId().isBlank()) {
            return result;
        }
        final Boolean emailVerified;
        try {
            emailVerified = identityProviderAdminPortOut.isEmailVerified(state.keycloakUserId());
        } catch (RuntimeException exception) {
            return result;
        }
        AccountProfileStatusResult.AccountInfoResult account = result.account();
        return new AccountProfileStatusResult(
                result.onboardingRequired(),
                new AccountProfileStatusResult.AccountInfoResult(
                        account.accountId(),
                        account.accountStatus(),
                        account.username(),
                        account.email(),
                        account.keycloakUserId(),
                        account.roleCode(),
                        account.permissionCodes(),
                        emailVerified
                ),
                result.profile(),
                result.employee(),
                result.customer(),
                result.partnerApplication(),
                result.organization()
        );
    }

    private AccountProfileStatusResult resolvePublicAvatarUrl(AccountProfileStatusResult result) {
        if (result == null || result.profile() == null || result.profile().userProfileId() == null) {
            return result;
        }
        UserProfile profileToResolve = new UserProfile();
        profileToResolve.setUserProfileId(result.profile().userProfileId());
        profileToResolve.setAvatarUrl(result.profile().avatarUrl());
        UserProfile resolvedProfile = userProfileAvatarPortIn.withResolvedAvatarUrl(profileToResolve);
        if (resolvedProfile == null) {
            return result;
        }
        String resolvedAvatarUrl = resolvedProfile.getAvatarUrl();
        if (Objects.equals(result.profile().avatarUrl(), resolvedAvatarUrl)) {
            return result;
        }

        AccountProfileStatusResult.ProfileInfoResult profile = result.profile();
        return new AccountProfileStatusResult(
                result.onboardingRequired(),
                result.account(),
                new AccountProfileStatusResult.ProfileInfoResult(
                        profile.userProfileId(),
                        profile.fullName(),
                        profile.dateOfBirth(),
                        profile.gender(),
                        profile.phoneNumber(),
                        profile.addressDetail(),
                        profile.provinceCode(),
                        profile.wardCode(),
                        profile.districtCode(),
                        profile.addressDisplay(),
                        profile.identifyCard(),
                        resolvedAvatarUrl,
                        profile.userProfileStatus()
                ),
                result.employee(),
                result.customer(),
                result.partnerApplication(),
                result.organization()
        );
    }

    private AccountProfileState reloadProfileState(UUID accountId) {
        return accountProfilePortOut.findProfileStateByAccountId(accountId)
                .orElseThrow(() -> new NotFoundException("Current account does not exist"));
    }

    private void requireField(Object value, String fieldName) {
        if (value == null) {
            throw new BadRequestException(fieldName + " must not be null");
        }
    }

    private void notifyApprovalSubmitted(
            Account account,
            ApprovalRequest approvalRequest,
            String title,
            String redirectUrl
    ) {
        if (notificationPortIn == null) {
            return;
        }
        notificationPortIn.sendWebNotification(new SendNotificationCommand(
                account.getAccountId(),
                NotificationType.ACCOUNT_PROFILE_SUBMITTED,
                title,
                "Hồ sơ của bạn đã được gửi đến nhóm duyệt.",
                redirectUrl,
                approvalRequest.getTargetSchema(),
                approvalRequest.getTargetTable(),
                approvalRequest.getTargetId()
        ));
    }

    private void notifyApprovalReviewers(ApprovalRequest approvalRequest, String targetRoleCode, String title) {
        ApprovalNotificationSupport.notifyApprovers(
                notificationPortIn,
                approvalRequest,
                targetRoleCode,
                NotificationType.ACCOUNT_PROFILE_SUBMITTED,
                title
        );
    }

    private void notifyParkingManagerCreator(UUID creatorAccountId, ApprovalRequest approvalRequest, String title) {
        if (creatorAccountId == null) {
            return;
        }
        ApprovalNotificationSupport.notifyAccount(
                notificationPortIn,
                creatorAccountId,
                NotificationType.ACCOUNT_PROFILE_SUBMITTED,
                title,
                "Parking Manager do bạn tạo đã hoàn tất hồ sơ và cần được duyệt.",
                "/admin/account?tab=onboarding&kind=internal-employee",
                approvalRequest.getTargetSchema(),
                approvalRequest.getTargetTable(),
                approvalRequest.getTargetId()
        );
    }
}
