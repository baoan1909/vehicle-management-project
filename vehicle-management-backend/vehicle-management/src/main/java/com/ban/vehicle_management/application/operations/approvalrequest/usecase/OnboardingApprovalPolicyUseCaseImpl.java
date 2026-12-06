package com.ban.vehicle_management.application.operations.approvalrequest.usecase;

import com.ban.vehicle_management.application.audit.auditlog.port.out.AuditLogPortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.operations.approvalrequest.model.command.UpdateOnboardingApprovalPoliciesCommand;
import com.ban.vehicle_management.application.operations.approvalrequest.model.result.OnboardingApprovalPoliciesResult;
import com.ban.vehicle_management.application.operations.approvalrequest.port.in.OnboardingApprovalPolicyPortIn;
import com.ban.vehicle_management.application.operations.approvalrequest.port.out.OnboardingApprovalPolicyPortOut;
import com.ban.vehicle_management.application.operations.approvalrequest.port.out.AvatarApprovalPolicyPortOut;
import com.ban.vehicle_management.domain.audit.auditlog.model.AuditLog;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.OnboardingApprovalPolicy;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.AvatarApprovalPolicy;
import com.ban.vehicle_management.shared.enumeration.operations.OnboardingApprovalPolicyType;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OnboardingApprovalPolicyUseCaseImpl implements OnboardingApprovalPolicyPortIn {
    private static final com.ban.vehicle_management.application.operations.approvalrequest.mapper.ApprovalPolicyResultMapper GENERATED_VALUES =
            org.mapstruct.factory.Mappers.getMapper(com.ban.vehicle_management.application.operations.approvalrequest.mapper.ApprovalPolicyResultMapper.class);


    public static final String REVIEW_PARTNER_REGISTRATION_ALL = "ORGANIZATION_REGISTRATION_REVIEW_ALL";
    public static final String REVIEW_CUSTOMER_ALL = "ONBOARDING_APPROVAL_REVIEW_CUSTOMER_ALL";
    private static final String AUDIT_ACTION = "ONBOARDING_AUTO_APPROVAL_POLICY_UPDATED";

    private final CurrentAccountPortIn currentAccountPortIn;
    private final OnboardingApprovalPolicyPortOut policyPortOut;
    private final AvatarApprovalPolicyPortOut avatarPolicyPortOut;
    private final AuditLogPortOut auditLogPortOut;
    private final Clock clock;

    public OnboardingApprovalPolicyUseCaseImpl(
            CurrentAccountPortIn currentAccountPortIn,
            OnboardingApprovalPolicyPortOut policyPortOut,
            AvatarApprovalPolicyPortOut avatarPolicyPortOut,
            AuditLogPortOut auditLogPortOut
    ) {
        this.currentAccountPortIn = currentAccountPortIn;
        this.policyPortOut = policyPortOut;
        this.avatarPolicyPortOut = avatarPolicyPortOut;
        this.auditLogPortOut = auditLogPortOut;
        this.clock = Clock.systemUTC();
    }

    @Override
    @Transactional(readOnly = true)
    public OnboardingApprovalPoliciesResult getPolicies() {
        requireConfigurationPermissions();
        return toResult(loadPolicy(OnboardingApprovalPolicyType.CUSTOMER_ONBOARDING, false),
                loadPolicy(OnboardingApprovalPolicyType.PARTNER_REGISTRATION, false), loadAvatarPolicy(false));
    }

    @Override
    @Transactional
    public OnboardingApprovalPoliciesResult updatePolicies(UpdateOnboardingApprovalPoliciesCommand command) {
        boolean canManageCustomer = currentAccountPortIn.hasPermission(REVIEW_CUSTOMER_ALL);
        boolean canManagePartner = currentAccountPortIn.hasPermission(REVIEW_PARTNER_REGISTRATION_ALL);
        if (!canManageCustomer && !canManagePartner) {
            currentAccountPortIn.requirePermission(REVIEW_CUSTOMER_ALL);
        }
        UUID actorAccountId = currentAccountPortIn.getCurrentAccountIdOrThrow();
        Instant changedAt = Instant.now(clock);
        OnboardingApprovalPolicy customer = loadPolicy(OnboardingApprovalPolicyType.CUSTOMER_ONBOARDING, true);
        OnboardingApprovalPolicy partner = loadPolicy(OnboardingApprovalPolicyType.PARTNER_REGISTRATION, true);
        AvatarApprovalPolicy avatar = loadAvatarPolicy(true);

        if (command.customerAutoApproveEnabled() != customer.isAutoApproveEnabled()) {
            currentAccountPortIn.requirePermission(REVIEW_CUSTOMER_ALL);
            updatePolicy(customer, command.customerAutoApproveEnabled(), actorAccountId, changedAt);
        }
        if (command.partnerAutoApproveEnabled() != partner.isAutoApproveEnabled()) {
            currentAccountPortIn.requirePermission(REVIEW_PARTNER_REGISTRATION_ALL);
            updatePolicy(partner, command.partnerAutoApproveEnabled(), actorAccountId, changedAt);
        }
        if (command.avatarAutoApproveEnabled() != avatar.isAutoApproveEnabled()) {
            currentAccountPortIn.requirePermission(REVIEW_CUSTOMER_ALL);
            currentAccountPortIn.requirePermission(REVIEW_PARTNER_REGISTRATION_ALL);
            updateAvatarPolicy(avatar, command.avatarAutoApproveEnabled(), actorAccountId, changedAt);
        }
        return toResult(customer, partner, avatar);
    }

    private void requireConfigurationPermissions() {
        if (currentAccountPortIn.hasPermission(REVIEW_PARTNER_REGISTRATION_ALL)) {
            return;
        }
        currentAccountPortIn.requirePermission(REVIEW_CUSTOMER_ALL);
    }

    private OnboardingApprovalPolicy loadPolicy(OnboardingApprovalPolicyType type, boolean forUpdate) {
        return (forUpdate ? policyPortOut.findByTypeForUpdate(type) : policyPortOut.findByType(type))
                .orElseThrow(() -> new NotFoundException("Onboarding approval policy is not configured: " + type));
    }

    private AvatarApprovalPolicy loadAvatarPolicy(boolean forUpdate) {
        return (forUpdate ? avatarPolicyPortOut.findPolicyForUpdate() : avatarPolicyPortOut.findPolicy())
                .orElseThrow(() -> new NotFoundException("Avatar approval policy is not configured"));
    }

    private void updateAvatarPolicy(AvatarApprovalPolicy policy, boolean enabled, UUID actorAccountId, Instant changedAt) {
        boolean previousEnabled = policy.isAutoApproveEnabled();
        Instant previousEffectiveFrom = policy.getEffectiveFrom();
        if (!policy.updateEnabled(enabled, actorAccountId, changedAt)) return;
        AvatarApprovalPolicy saved = avatarPolicyPortOut.save(policy);
        AuditLog auditLog = new AuditLog();
        auditLog.setAuditLogId(UUID.randomUUID());
        auditLog.setActorAccountId(actorAccountId);
        auditLog.setAction(AUDIT_ACTION);
        auditLog.setTargetSchema("operations");
        auditLog.setTargetTable("avatar_approval_policies");
        auditLog.setTargetId(saved.getPolicyId());
        auditLog.setOldData(Map.of("autoApproveEnabled", previousEnabled,
                "effectiveFrom", previousEffectiveFrom == null ? "" : previousEffectiveFrom.toString()));
        auditLog.setNewData(Map.of("autoApproveEnabled", saved.isAutoApproveEnabled(),
                "effectiveFrom", saved.getEffectiveFrom() == null ? "" : saved.getEffectiveFrom().toString()));
        auditLogPortOut.save(auditLog);
    }

    private void updatePolicy(
            OnboardingApprovalPolicy policy,
            boolean enabled,
            UUID actorAccountId,
            Instant changedAt
    ) {
        boolean previousEnabled = policy.isAutoApproveEnabled();
        Instant previousEffectiveFrom = policy.getEffectiveFrom();
        if (!policy.updateEnabled(enabled, actorAccountId, changedAt)) {
            return;
        }
        OnboardingApprovalPolicy saved = policyPortOut.save(policy);
        AuditLog auditLog = new AuditLog();
        auditLog.setAuditLogId(UUID.randomUUID());
        auditLog.setActorAccountId(actorAccountId);
        auditLog.setAction(AUDIT_ACTION);
        auditLog.setTargetSchema("operations");
        auditLog.setTargetTable("onboarding_approval_policies");
        auditLog.setTargetId(saved.getPolicyId());
        auditLog.setOldData(Map.of(
                "policyType", saved.getPolicyType().name(),
                "autoApproveEnabled", previousEnabled,
                "effectiveFrom", previousEffectiveFrom == null ? "" : previousEffectiveFrom.toString()
        ));
        auditLog.setNewData(Map.of(
                "policyType", saved.getPolicyType().name(),
                "autoApproveEnabled", saved.isAutoApproveEnabled(),
                "effectiveFrom", saved.getEffectiveFrom() == null ? "" : saved.getEffectiveFrom().toString()
        ));
        auditLogPortOut.save(auditLog);
    }

    private OnboardingApprovalPoliciesResult toResult(
            OnboardingApprovalPolicy customer,
            OnboardingApprovalPolicy partner,
            AvatarApprovalPolicy avatar
    ) {
        return GENERATED_VALUES.toOnboardingApprovalPoliciesResult(java.util.Objects.requireNonNull(customer), java.util.Objects.requireNonNull(partner), java.util.Objects.requireNonNull(avatar));
    }
}
