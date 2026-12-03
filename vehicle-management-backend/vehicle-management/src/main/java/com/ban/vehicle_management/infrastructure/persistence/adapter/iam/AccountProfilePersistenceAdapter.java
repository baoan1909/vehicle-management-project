package com.ban.vehicle_management.infrastructure.persistence.adapter.iam;

import org.springframework.data.domain.PageRequest;
import com.ban.vehicle_management.infrastructure.mapper.operations.ApprovalRequestPersistenceMapper;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.application.iam.account.port.out.AccountProfilePortOut;
import com.ban.vehicle_management.domain.iam.account.model.Account;
import com.ban.vehicle_management.domain.iam.account.model.AccountProfileState;
import com.ban.vehicle_management.domain.iam.account.policy.EffectiveAccountAccessPolicy;
import com.ban.vehicle_management.domain.people.customer.model.Customer;
import com.ban.vehicle_management.domain.people.employee.model.Employee;
import com.ban.vehicle_management.domain.people.userprofile.model.UserProfile;
import com.ban.vehicle_management.infrastructure.mapper.iam.AccountPersistenceMapper;
import com.ban.vehicle_management.infrastructure.mapper.people.CustomerPersistenceMapper;
import com.ban.vehicle_management.infrastructure.mapper.people.EmployeePersistenceMapper;
import com.ban.vehicle_management.infrastructure.mapper.people.UserProfilePersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.AccountEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.RoleEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.operations.ApprovalRequestEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.people.CustomerEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.people.EmployeeEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.people.UserProfileEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.OrganizationEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.AccountRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.OrganizationMembershipRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.MemberParkingLotScopeRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.OrganizationRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.RolePermissionRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.RoleRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.operations.ApprovalRequestRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.people.CustomerRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.people.EmployeeRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.people.UserProfileRepository;
import com.ban.vehicle_management.shared.enumeration.iam.AdminProvisionableAccountRoleCode;
import com.ban.vehicle_management.shared.enumeration.iam.OrganizationMembershipStatus;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.IdentifierGenerationUtils;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class AccountProfilePersistenceAdapter implements AccountProfilePortOut {

    private static final String PARTNER_REGISTRATION_REQUEST_TYPE = "PARTNER_REGISTRATION";
    private static final String PARTNER_REGISTRATION_TARGET_SCHEMA = "iam";
    private static final String PARTNER_REGISTRATION_TARGET_TABLE = "accounts";
    private static final String INTERNAL_EMPLOYEE_REQUEST_TYPE = "INTERNAL_EMPLOYEE_ONBOARDING";
    private static final String INTERNAL_EMPLOYEE_TARGET_SCHEMA = "people";
    private static final String INTERNAL_EMPLOYEE_TARGET_TABLE = "employees";
    private static final EffectiveAccountAccessPolicy EFFECTIVE_ACCESS_POLICY =
            new EffectiveAccountAccessPolicy();

    private final ApprovalRequestPersistenceMapper approvalRequestPersistenceMapper;
    private final AccountRepository accountRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserProfileRepository userProfileRepository;
    private final CustomerRepository customerRepository;
    private final EmployeeRepository employeeRepository;
    private final ApprovalRequestRepository approvalRequestRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMembershipRepository organizationMembershipRepository;
    private final MemberParkingLotScopeRepository memberParkingLotScopeRepository;
    private final AccountPersistenceMapper accountPersistenceMapper;
    private final UserProfilePersistenceMapper userProfilePersistenceMapper;
    private final CustomerPersistenceMapper customerPersistenceMapper;
    private final EmployeePersistenceMapper employeePersistenceMapper;

    public AccountProfilePersistenceAdapter(
            AccountRepository accountRepository,
            RoleRepository roleRepository,
            RolePermissionRepository rolePermissionRepository,
            UserProfileRepository userProfileRepository,
            CustomerRepository customerRepository,
            EmployeeRepository employeeRepository,
            ApprovalRequestRepository approvalRequestRepository,
            OrganizationRepository organizationRepository,
            OrganizationMembershipRepository organizationMembershipRepository,
            MemberParkingLotScopeRepository memberParkingLotScopeRepository,
            AccountPersistenceMapper accountPersistenceMapper,
            UserProfilePersistenceMapper userProfilePersistenceMapper,
            CustomerPersistenceMapper customerPersistenceMapper,
            EmployeePersistenceMapper employeePersistenceMapper,
            ApprovalRequestPersistenceMapper approvalRequestPersistenceMapper
    ) {
        this.approvalRequestPersistenceMapper = approvalRequestPersistenceMapper;
        this.accountRepository = accountRepository;
        this.roleRepository = roleRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.userProfileRepository = userProfileRepository;
        this.customerRepository = customerRepository;
        this.employeeRepository = employeeRepository;
        this.approvalRequestRepository = approvalRequestRepository;
        this.organizationRepository = organizationRepository;
        this.organizationMembershipRepository = organizationMembershipRepository;
        this.memberParkingLotScopeRepository = memberParkingLotScopeRepository;
        this.accountPersistenceMapper = accountPersistenceMapper;
        this.userProfilePersistenceMapper = userProfilePersistenceMapper;
        this.customerPersistenceMapper = customerPersistenceMapper;
        this.employeePersistenceMapper = employeePersistenceMapper;
    }

    @Override
    public Optional<ApprovalRequest> findPendingOnboarding(UUID accountId) {
        return approvalRequestRepository.findOwnOnboarding(accountId, ApprovalRequestStatus.PENDING,
                List.of("SYSTEM_ADMIN_ONBOARDING", "PARTNER_REGISTRATION", "INTERNAL_EMPLOYEE_ONBOARDING", "CUSTOMER_ONBOARDING"),
                PageRequest.of(0, 1)).stream().findFirst()
                .map(approvalRequestPersistenceMapper::toDomain);
    }

    @Override
    public Optional<ApprovalRequest> findPendingOnboardingForUpdate(UUID accountId) {
        return approvalRequestRepository.findOwnOnboardingForUpdate(accountId, ApprovalRequestStatus.PENDING,
                List.of("SYSTEM_ADMIN_ONBOARDING", "PARTNER_REGISTRATION", "INTERNAL_EMPLOYEE_ONBOARDING", "CUSTOMER_ONBOARDING"),
                PageRequest.of(0, 1)).stream().findFirst()
                .map(approvalRequestPersistenceMapper::toDomain);
    }

    @Override
    public void savePendingOnboarding(ApprovalRequest request) {
        approvalRequestRepository.saveAndFlush(approvalRequestPersistenceMapper.toEntity(request));
    }

    @Override
    public boolean existsByPhoneNumber(String phoneNumber) {
        return userProfileRepository.existsByPhoneNumber(phoneNumber);
    }

    @Override
    public boolean existsByIdentifyCard(String identifyCard) {
        return userProfileRepository.existsByIdentifyCard(identifyCard);
    }

    @Override
    public boolean existsByPhoneNumberAndUserProfileIdNot(String phoneNumber, UUID userProfileId) {
        return userProfileRepository.existsByPhoneNumberAndUserProfileIdNot(phoneNumber, userProfileId);
    }

    @Override
    public boolean existsByIdentifyCardAndUserProfileIdNot(String identifyCard, UUID userProfileId) {
        return userProfileRepository.existsByIdentifyCardAndUserProfileIdNot(identifyCard, userProfileId);
    }

    @Override
    public Optional<AccountProfileState> findProfileStateByAccountId(UUID accountId) {
        return accountRepository.findById(accountId)
                .map(this::toProfileState);
    }

    @Override
    public Account completeProfileOnly(UUID accountId, UserProfile userProfile) {
        AccountEntity accountEntity = accountRepository.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Account does not exist"));

        saveUserProfile(userProfile);
        accountEntity.setUserProfileId(userProfile.getUserProfileId());

        return accountPersistenceMapper.toDomain(accountRepository.save(accountEntity));
    }

    @Override
    public Account completeProfile(UUID accountId, UserProfile userProfile, Customer customer) {
        AccountEntity accountEntity = accountRepository.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Account does not exist"));

        saveUserProfile(userProfile);

        customer.setCustomerCode(IdentifierGenerationUtils.generateCustomerCode(customer.getCustomerId()));
        customerRepository.save(customerPersistenceMapper.toEntity(customer));

        accountEntity.setUserProfileId(userProfile.getUserProfileId());
        accountEntity.setStatus(AccountStatus.ACTIVE);

        return accountPersistenceMapper.toDomain(accountRepository.save(accountEntity));
    }

    @Override
    public Account completeInternalProfile(UUID accountId, UserProfile userProfile, Employee employee) {
        AccountEntity accountEntity = accountRepository.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Account does not exist"));

        saveUserProfile(userProfile);
        employeeRepository.save(employeePersistenceMapper.toEntity(employee));

        accountEntity.setUserProfileId(userProfile.getUserProfileId());
        return accountPersistenceMapper.toDomain(accountRepository.save(accountEntity));
    }

    @Override
    public AccountProfileState updateProfile(UUID accountId, UserProfile userProfile) {
        AccountEntity accountEntity = accountRepository.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Account does not exist"));

        UUID userProfileId = accountEntity.getUserProfileId();
        if (userProfileId == null) {
            throw new NotFoundException("User profile does not exist");
        }

        UserProfileEntity existingUserProfileEntity = userProfileRepository.findById(userProfileId)
                .orElseThrow(() -> new NotFoundException("User profile does not exist"));

        applyUserProfileChanges(existingUserProfileEntity, userProfile);

        userProfileRepository.save(existingUserProfileEntity);
        return toProfileState(accountEntity);
    }

    private void saveUserProfile(UserProfile userProfile) {
        UserProfileEntity userProfileEntity = userProfileRepository.findById(userProfile.getUserProfileId())
                .map(existingUserProfileEntity -> applyUserProfileChanges(existingUserProfileEntity, userProfile))
                .orElseGet(() -> userProfilePersistenceMapper.toEntity(userProfile));
        userProfileRepository.save(userProfileEntity);
    }

    private UserProfileEntity applyUserProfileChanges(
            UserProfileEntity userProfileEntity,
            UserProfile userProfile
    ) {
        userProfileEntity.setFullName(userProfile.getFullName());
        userProfileEntity.setPhoneNumber(userProfile.getPhoneNumber());
        userProfileEntity.setDateOfBirth(userProfile.getDateOfBirth());
        userProfileEntity.setGender(userProfile.getGender());
        userProfileEntity.setAddressDetail(userProfile.getAddressDetail());
        userProfileEntity.setProvinceCode(userProfile.getProvinceCode());
        userProfileEntity.setWardCode(userProfile.getWardCode());
        userProfileEntity.setDistrictCode(userProfile.getDistrictCode());
        userProfileEntity.setAddressDisplay(userProfile.getAddressDisplay());
        userProfileEntity.setIdentifyCard(userProfile.getIdentifyCard());
        userProfileEntity.setStatus(userProfile.getStatus());
        return userProfileEntity;
    }

    private AccountProfileState toProfileState(AccountEntity accountEntity) {
        UUID userProfileId = accountEntity.getUserProfileId();
        UserProfileEntity userProfileEntity = resolveUserProfile(userProfileId);
        EmployeeEntity employeeEntity = resolveEmployee(userProfileId);
        CustomerEntity customerEntity = resolveCustomer(userProfileId);
        RoleEntity roleEntity = resolveRole(accountEntity.getRoleId());
        String roleCode = roleEntity == null ? null : roleEntity.getCode();
        ApprovalRequestEntity partnerApproval = resolveLatestPartnerApproval(accountEntity.getAccountId(), roleCode);

        return new AccountProfileState(
                accountEntity.getAccountId(),
                accountEntity.getUsername(),
                accountEntity.getEmail(),
                accountEntity.getKeycloakUserId(),
                roleCode,
                userProfileId,
                userProfileEntity == null ? null : userProfileEntity.getFullName(),
                userProfileEntity == null ? null : userProfileEntity.getDateOfBirth(),
                userProfileEntity == null ? null : userProfileEntity.getGender(),
                userProfileEntity == null ? null : userProfileEntity.getPhoneNumber(),
                userProfileEntity == null ? null : userProfileEntity.getAddressDetail(),
                userProfileEntity == null ? null : userProfileEntity.getProvinceCode(),
                userProfileEntity == null ? null : userProfileEntity.getWardCode(),
                userProfileEntity == null ? null : userProfileEntity.getDistrictCode(),
                userProfileEntity == null ? null : userProfileEntity.getAddressDisplay(),
                userProfileEntity == null ? null : userProfileEntity.getIdentifyCard(),
                null,
                userProfileEntity == null ? null : userProfileEntity.getStatus(),
                employeeEntity == null ? null : employeeEntity.getEmployeeId(),
                employeeEntity == null ? null : employeeEntity.getEmployeeCode(),
                employeeEntity == null ? null : employeeEntity.getJobTitle(),
                employeeEntity == null ? null : employeeEntity.getHiredAt(),
                employeeEntity == null ? null : employeeEntity.getStatus(),
                customerEntity == null ? null : customerEntity.getCustomerId(),
                customerEntity == null ? null : customerEntity.getCustomerCode(),
                customerEntity == null ? null : customerEntity.getCustomerType(),
                customerEntity == null ? null : customerEntity.getStatus(),
                customerEntity == null ? null : customerEntity.getApprovalStatus(),
                accountEntity.getStatus(),
                resolveEffectivePermissionCodes(
                        accountEntity,
                        roleCode,
                        roleEntity != null && Boolean.TRUE.equals(roleEntity.getIsActive()),
                        employeeEntity,
                        customerEntity
                ),
                partnerApproval == null ? null : partnerApproval.getApprovalRequestId(),
                partnerApproval == null ? null : enumName(partnerApproval.getStatus()),
                partnerApproval == null ? null : partnerApproval.getNote(),
                organizationCode(partnerApproval),
                organizationName(partnerApproval),
                organizationAddressDetail(partnerApproval),
                organizationProvinceCode(partnerApproval),
                organizationWardCode(partnerApproval),
                organizationDistrictCode(partnerApproval),
                organizationAddressDisplay(partnerApproval),
                approvedOrganizationId(partnerApproval),
                approvedOrganizationStatus(partnerApproval)
        );
    }

    private OrganizationEntity resolveApprovedOrganization(ApprovalRequestEntity approval) {
        if (approval == null
                || !com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus.APPROVED.equals(approval.getStatus())
                || approval.getDecisionData() == null) {
            return null;
        }
        String organizationId = approval.getDecisionData().get("organizationId");
        if (organizationId == null || organizationId.isBlank()) {
            return null;
        }
        try {
            return organizationRepository.findById(UUID.fromString(organizationId)).orElse(null);
        } catch (IllegalArgumentException invalidUuid) {
            return null;
        }
    }

    private String organizationCode(ApprovalRequestEntity approval) {
        OrganizationEntity organization = resolveApprovedOrganization(approval);
        if (organization != null) {
            return organization.getCode();
        }
        return valueOf(approval, "organizationCode");
    }

    private String organizationName(ApprovalRequestEntity approval) {
        OrganizationEntity organization = resolveApprovedOrganization(approval);
        if (organization != null) {
            return organization.getName();
        }
        return valueOf(approval, "organizationName");
    }

    private String organizationAddressDetail(ApprovalRequestEntity approval) {
        OrganizationEntity organization = resolveApprovedOrganization(approval);
        if (organization != null) {
            return organization.getAddressDetail();
        }
        return valueOf(approval, "organizationAddressDetail");
    }

    private String organizationProvinceCode(ApprovalRequestEntity approval) {
        OrganizationEntity organization = resolveApprovedOrganization(approval);
        if (organization != null) {
            return organization.getProvinceCode();
        }
        return valueOf(approval, "organizationProvinceCode");
    }

    private String organizationWardCode(ApprovalRequestEntity approval) {
        OrganizationEntity organization = resolveApprovedOrganization(approval);
        if (organization != null) {
            return organization.getWardCode();
        }
        return valueOf(approval, "organizationWardCode");
    }

    private String organizationDistrictCode(ApprovalRequestEntity approval) {
        OrganizationEntity organization = resolveApprovedOrganization(approval);
        if (organization != null) {
            return organization.getDistrictCode();
        }
        return valueOf(approval, "organizationDistrictCode");
    }

    private String organizationAddressDisplay(ApprovalRequestEntity approval) {
        OrganizationEntity organization = resolveApprovedOrganization(approval);
        if (organization != null) {
            return organization.getAddressDisplay();
        }
        return valueOf(approval, "organizationAddressDisplay");
    }

    private UUID approvedOrganizationId(ApprovalRequestEntity approval) {
        OrganizationEntity organization = resolveApprovedOrganization(approval);
        return organization == null ? null : organization.getOrganizationId();
    }

    private String approvedOrganizationStatus(ApprovalRequestEntity approval) {
        OrganizationEntity organization = resolveApprovedOrganization(approval);
        return organization == null ? null : enumName(organization.getStatus());
    }

    private ApprovalRequestEntity resolveLatestPartnerApproval(UUID accountId, String roleCode) {
        if (accountId == null || !AdminProvisionableAccountRoleCode.PARTNER_ADMIN.name().equals(roleCode)) {
            return null;
        }
        return approvalRequestRepository
                .findTopByRequestedByAndRequestTypeAndTargetSchemaAndTargetTableOrderByCreatedAtDesc(
                        accountId,
                        PARTNER_REGISTRATION_REQUEST_TYPE,
                        PARTNER_REGISTRATION_TARGET_SCHEMA,
                        PARTNER_REGISTRATION_TARGET_TABLE
                )
                .orElse(null);
    }

    private String valueOf(ApprovalRequestEntity approval, String key) {
        if (approval == null || approval.getRequestData() == null) {
            return null;
        }
        return approval.getRequestData().get(key);
    }

    private String enumName(Enum<?> value) {
        return value == null ? null : value.name();
    }

    private RoleEntity resolveRole(UUID roleId) {
        if (roleId == null) {
            return null;
        }

        return roleRepository.findById(roleId).orElse(null);
    }

    private UserProfileEntity resolveUserProfile(UUID userProfileId) {
        if (userProfileId == null) {
            return null;
        }
        return userProfileRepository.findById(userProfileId).orElse(null);
    }

    private CustomerEntity resolveCustomer(UUID userProfileId) {
        if (userProfileId == null) {
            return null;
        }
        return customerRepository.findByUserProfileId(userProfileId).orElse(null);
    }

    private EmployeeEntity resolveEmployee(UUID userProfileId) {
        if (userProfileId == null) {
            return null;
        }
        return employeeRepository.findByUserProfileId(userProfileId).orElse(null);
    }

    private List<String> resolveEffectivePermissionCodes(
            AccountEntity accountEntity,
            String roleCode,
            boolean roleActive,
            EmployeeEntity employeeEntity,
            CustomerEntity customerEntity
    ) {
        Set<String> assignedPermissions = rolePermissionRepository
                .findActivePermissionCodesByRoleId(accountEntity.getRoleId());
        Set<UUID> activeOrganizationIds = (AdminProvisionableAccountRoleCode.PARTNER_ADMIN.name().equals(roleCode)
                || assignedPermissions.stream().anyMatch(this::requiresOrganizationScope))
                ? safeSet(organizationMembershipRepository.findActiveOrganizationIdsByAccountId(
                        accountEntity.getAccountId(), OrganizationMembershipStatus.ACTIVE))
                : Set.of();
        Set<UUID> assignedParkingLotIds = assignedPermissions.contains("PARKING_SCOPE_ASSIGNED")
                ? safeSet(memberParkingLotScopeRepository.findActiveParkingLotIdsByAccountId(
                        accountEntity.getAccountId(), OrganizationMembershipStatus.ACTIVE))
                : Set.of();
        boolean onboardingRequired = resolveOnboardingRequired(
                roleCode,
                accountEntity.getUserProfileId() != null,
                employeeEntity != null,
                customerEntity != null,
                !activeOrganizationIds.isEmpty());
        ApprovalRequestStatus onboardingApprovalStatus = employeeEntity == null ? null
                : approvalRequestRepository
                .findTopByRequestTypeAndTargetSchemaAndTargetTableAndTargetIdOrderByCreatedAtDesc(
                        INTERNAL_EMPLOYEE_REQUEST_TYPE,
                        INTERNAL_EMPLOYEE_TARGET_SCHEMA,
                        INTERNAL_EMPLOYEE_TARGET_TABLE,
                        employeeEntity.getEmployeeId())
                .map(ApprovalRequestEntity::getStatus)
                .orElse(null);
        EffectiveAccountAccessPolicy.AccessState accessState = new EffectiveAccountAccessPolicy.AccessState(
                roleCode,
                roleActive,
                !activeOrganizationIds.isEmpty(),
                activeOrganizationIds,
                assignedParkingLotIds,
                accountEntity.getStatus(),
                employeeEntity == null ? null : employeeEntity.getStatus(),
                customerEntity == null ? null : customerEntity.getStatus(),
                customerEntity == null ? null : customerEntity.getApprovalStatus(),
                onboardingRequired,
                onboardingApprovalStatus
        );
        if (accountEntity.getRoleId() == null || !EFFECTIVE_ACCESS_POLICY.canUseEffectivePermissions(accessState)) {
            return List.of();
        }

        return EFFECTIVE_ACCESS_POLICY.resolveEffectivePermissionCodes(
                        accessState,
                        assignedPermissions
                )
                .stream()
                .toList();
    }

    private boolean resolveOnboardingRequired(
            String roleCode,
            boolean profilePresent,
            boolean employeePresent,
            boolean customerPresent,
            boolean activeOrganizationMembership
    ) {
        if (!profilePresent) {
            return true;
        }
        AdminProvisionableAccountRoleCode role;
        try {
            role = roleCode == null ? null : AdminProvisionableAccountRoleCode.valueOf(roleCode);
        } catch (IllegalArgumentException ignored) {
            role = null;
        }
        if (AdminProvisionableAccountRoleCode.CUSTOMER.equals(role)) {
            return !customerPresent;
        }
        if (AdminProvisionableAccountRoleCode.EMPLOYEE.equals(role)
                || AdminProvisionableAccountRoleCode.PARKING_MANAGER.equals(role)) {
            return !employeePresent;
        }
        if (AdminProvisionableAccountRoleCode.PARTNER_ADMIN.equals(role)) {
            return !activeOrganizationMembership;
        }
        return false;
    }

    private boolean requiresOrganizationScope(String permissionCode) {
        return "PARKING_SCOPE_PARTNER".equals(permissionCode)
                || "WALLET_SCOPE_PARTNER".equals(permissionCode)
                || (permissionCode != null && permissionCode.endsWith("_PARTNER"))
                || "ORGANIZATION_PROFILE_READ_OWN".equals(permissionCode)
                || "ORGANIZATION_PROFILE_UPDATE_REQUEST_OWN".equals(permissionCode);
    }

    private <T> Set<T> safeSet(Set<T> values) {
        return values == null ? Set.of() : Set.copyOf(values);
    }
}
