package com.ban.vehicle_management.infrastructure.persistence.adapter.iam;

import com.ban.vehicle_management.application.iam.account.model.command.RegisterAccountCommand;
import com.ban.vehicle_management.application.iam.account.port.out.AccountRegistrationPortOut;
import com.ban.vehicle_management.domain.iam.account.model.Account;
import com.ban.vehicle_management.domain.people.userprofile.model.UserProfile;
import com.ban.vehicle_management.infrastructure.mapper.people.UserProfilePersistenceMapper;
import com.ban.vehicle_management.infrastructure.mapper.iam.AccountPersistenceMapper;
import com.ban.vehicle_management.infrastructure.persistence.database.entity.iam.RoleEntity;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.AccountRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.RoleRepository;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.people.UserProfileRepository;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import com.ban.vehicle_management.shared.enumeration.iam.AdminProvisionableAccountRoleCode;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
public class AccountRegistrationPersistenceAdapter implements AccountRegistrationPortOut {
    private static final com.ban.vehicle_management.infrastructure.mapper.iam.IamTransferMapper GENERATED_TRANSFERS = org.mapstruct.factory.Mappers.getMapper(com.ban.vehicle_management.infrastructure.mapper.iam.IamTransferMapper.class);


    private final AccountRepository accountRepository;
    private final RoleRepository roleRepository;
    private final UserProfileRepository userProfileRepository;
    private final AccountPersistenceMapper accountPersistenceMapper;
    private final UserProfilePersistenceMapper userProfilePersistenceMapper;

    public AccountRegistrationPersistenceAdapter(
            AccountRepository accountRepository,
            RoleRepository roleRepository,
            UserProfileRepository userProfileRepository,
            AccountPersistenceMapper accountPersistenceMapper,
            UserProfilePersistenceMapper userProfilePersistenceMapper
    ) {
        this.accountRepository = accountRepository;
        this.roleRepository = roleRepository;
        this.userProfileRepository = userProfileRepository;
        this.accountPersistenceMapper = accountPersistenceMapper;
        this.userProfilePersistenceMapper = userProfilePersistenceMapper;
    }

    @Override
    public boolean existsByUsername(String username) {
        return accountRepository.existsByUsername(username);
    }

    @Override
    public boolean existsByEmail(String email) {
        return accountRepository.existsByEmail(email);
    }

    @Override
    public Optional<String> findKeycloakUserIdByEmail(String email) {
        return accountRepository.findByEmail(email)
                .map(account -> account.getKeycloakUserId())
                .filter(keycloakUserId -> keycloakUserId != null && !keycloakUserId.isBlank());
    }

    @Override
    public Optional<Account> findByEmail(String email) {
        return accountRepository.findByEmail(email)
                .map(accountPersistenceMapper::toDomain);
    }

    @Override
    public Account registerAccount(RegisterAccountCommand command, String keycloakUserId, UserProfile userProfile) {
        return registerPendingAccount(
                command,
                keycloakUserId,
                userProfile,
                AdminProvisionableAccountRoleCode.CUSTOMER
        );
    }

    @Override
    public Account registerPendingAccount(
            RegisterAccountCommand command,
            String keycloakUserId,
            UserProfile userProfile,
            AdminProvisionableAccountRoleCode roleCode
    ) {
        RoleEntity accountRole = roleRepository.findByCode(roleCode.name())
                .orElseThrow(() -> new NotFoundException(roleCode.name() + " role is not configured"));

        UUID accountId = UUID.randomUUID();

        userProfileRepository.save(userProfilePersistenceMapper.toEntity(userProfile));

        Account account = new Account();
        account.setAccountId(accountId);
        account.setUserProfileId(userProfile.getUserProfileId());
        account.setKeycloakUserId(keycloakUserId);
        GENERATED_TRANSFERS.applyAccountTransfer6(java.util.Objects.requireNonNull(command), account);
        account.setRoleId(accountRole.getRoleId());
        account.setStatus(AccountStatus.PENDING);
        account.setFailedLoginCount(0);
        return accountPersistenceMapper.toDomain(accountRepository.save(accountPersistenceMapper.toEntity(account)));
    }
}
