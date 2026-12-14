package com.ban.vehicle_management.application.catalog.priceplan.usecase;

import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogRevisionKind;
import com.ban.vehicle_management.domain.catalog.revision.policy.CatalogRevisionPolicy;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogLifecycleStatus;
import com.ban.vehicle_management.application.catalog.priceplan.port.in.PricePlanPortIn;
import com.ban.vehicle_management.application.catalog.authorization.CatalogAccessGuard;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.catalog.priceplan.port.out.PricePlanPortOut;
import com.ban.vehicle_management.application.notification.notification.model.BroadcastNotificationCommand;
import com.ban.vehicle_management.application.notification.notification.port.in.NotificationPortIn;
import com.ban.vehicle_management.domain.catalog.priceplan.model.PricePlan;
import com.ban.vehicle_management.domain.catalog.priceplan.policy.PricePlanPolicy;
import com.ban.vehicle_management.shared.enumeration.catalog.PricePlanAppliesTo;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PricePlanUseCaseImpl implements PricePlanPortIn {

    @Override
    @Transactional(readOnly = true)
    public List<PricePlan> getPricePlans(Boolean isActive, PricePlanAppliesTo appliesTo, LocalDate effectiveDate, String keyword, CatalogLifecycleStatus lifecycleStatus) {
        return getPricePlans(isActive, appliesTo, effectiveDate, keyword).stream()
                .filter(item -> lifecycleStatus == null || item.getLifecycleStatus() == lifecycleStatus)
                .toList();
    }

    private static final String CREATE = "PRICE_PLAN_CREATE_ALL";
    private static final String READ = "PRICE_PLAN_READ_ALL";
    private static final String UPDATE = "PRICE_PLAN_UPDATE_ALL";
    private static final String DELETE = "PRICE_PLAN_DELETE_ALL";

    private final PricePlanPortOut pricePlanPortOut;
    private final CurrentAccountPortIn currentAccountPortIn;
    private final CatalogAccessGuard catalogAccessGuard;
    private final NotificationPortIn notificationPortIn;
    private final PricePlanPolicy pricePlanPolicy = new PricePlanPolicy();

    public PricePlanUseCaseImpl(
            PricePlanPortOut pricePlanPortOut,
            NotificationPortIn notificationPortIn,
            CurrentAccountPortIn currentAccountPortIn,
            CatalogAccessGuard catalogAccessGuard
    ) {
        this.pricePlanPortOut = pricePlanPortOut;
        this.notificationPortIn = notificationPortIn;
        this.currentAccountPortIn = currentAccountPortIn;
        this.catalogAccessGuard = catalogAccessGuard;
    }

    @Override
    @Transactional
    public PricePlan createPricePlan(PricePlan pricePlan) {
        currentAccountPortIn.requirePermission(CREATE);
        pricePlan.setLifecycleStatus(CatalogLifecycleStatus.DRAFT);
        pricePlanPolicy.initialize(pricePlan);
        pricePlan.setOrganizationId(catalogAccessGuard.writableOrganizationId());

        if (pricePlanPortOut.existsByCodeInOrganization(pricePlan.getCode(), pricePlan.getOrganizationId())) {
            throw new ConflictException("Price plan code already exists");
        }

        validateActiveOverlap(pricePlan, null);

        pricePlan.setPricePlanId(UUID.randomUUID());
        return pricePlanPortOut.save(pricePlan);
    }

    @Override
    @Transactional(readOnly = true)
    public PricePlan getPricePlanById(UUID pricePlanId) {
        currentAccountPortIn.requirePermission(READ);
        PricePlan pricePlan = pricePlanPortOut.findById(pricePlanId)
                .orElseThrow(() -> new NotFoundException("Price plan not found"));
        catalogAccessGuard.ensureReadable(pricePlan.getOrganizationId());
        return pricePlan;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PricePlan> getPricePlans(
            Boolean isActive,
            PricePlanAppliesTo appliesTo,
            LocalDate effectiveDate,
            String keyword
    ) {
        currentAccountPortIn.requirePermission(READ);
        return pricePlanPortOut.findAll(isActive, appliesTo, effectiveDate, normalizeKeyword(keyword),
                catalogAccessGuard.visibleOrganizationIds());
    }

    @Override
    @Transactional
    public PricePlan updatePricePlan(UUID pricePlanId, PricePlan pricePlan) {
        return updateRevision(pricePlanId, pricePlan, false);
    }

    @Override
    @Transactional
    public PricePlan applyRevision(UUID pricePlanId, PricePlan pricePlan, ApprovalRequest approval) {
        CatalogRevisionPolicy.requireTarget(approval, CatalogRevisionKind.PRICE_PLAN, pricePlanId);
        currentAccountPortIn.requirePermission("PARKING_SCOPE_PARTNER");
        return updateRevision(pricePlanId, pricePlan, true);
    }

    private PricePlan updateRevision(UUID pricePlanId, PricePlan pricePlan, boolean approvedRevision) {
        currentAccountPortIn.requirePermission(UPDATE);
        PricePlan existingPricePlan = lockWritablePricePlan(pricePlanId);

        if (approvedRevision && !(existingPricePlan.getLifecycleStatus() == CatalogLifecycleStatus.ACTIVE)) {
            throw new ConflictException("Bản đang áp dụng đã thay đổi. Hãy tải lại danh sách.");
        }
        if (!approvedRevision && existingPricePlan.getLifecycleStatus() == CatalogLifecycleStatus.ACTIVE) {
            throw new ConflictException("Kế hoạch giá đang áp dụng không thể chỉnh sửa. Hãy tạo bản nháp mới.");
        }

        existingPricePlan.setCode(pricePlan.getCode());
        existingPricePlan.setName(pricePlan.getName());
        existingPricePlan.setDescription(pricePlan.getDescription());
        existingPricePlan.setEffectiveFrom(pricePlan.getEffectiveFrom());
        existingPricePlan.setEffectiveTo(pricePlan.getEffectiveTo());

        pricePlanPolicy.initialize(existingPricePlan);

        if (pricePlanPortOut.existsByCodeInOrganizationExcludingId(existingPricePlan.getCode(),
                existingPricePlan.getOrganizationId(), pricePlanId)) {
            throw new ConflictException("Price plan code already exists");
        }

        validateActiveOverlap(existingPricePlan, pricePlanId);

        PricePlan savedPricePlan = pricePlanPortOut.save(existingPricePlan);
        notifyPricePlanChanged(savedPricePlan, "Bảng giá được cập nhật");
        return savedPricePlan;
    }

    @Override
    @Transactional
    public void deletePricePlan(UUID pricePlanId) {
        currentAccountPortIn.requirePermission(DELETE);
        PricePlan existingPricePlan = lockWritablePricePlan(pricePlanId);

        if (existingPricePlan.getLifecycleStatus() == CatalogLifecycleStatus.INACTIVE) {
            return;
        }

        pricePlanPolicy.deactivate(existingPricePlan);
        PricePlan savedPricePlan = pricePlanPortOut.save(existingPricePlan);
        notifyPricePlanChanged(savedPricePlan, "Bảng giá ngừng áp dụng");
    }

    @Override
    @Transactional
    public PricePlan activatePricePlan(UUID pricePlanId) {
        currentAccountPortIn.requirePermission(UPDATE);
        PricePlan existingPricePlan = lockWritablePricePlan(pricePlanId);

        pricePlanPolicy.activate(existingPricePlan);
        validateActiveOverlap(existingPricePlan, pricePlanId);

        PricePlan savedPricePlan = pricePlanPortOut.save(existingPricePlan);
        notifyPricePlanChanged(savedPricePlan, "Bảng giá được kích hoạt");
        return savedPricePlan;
    }

    private void validateActiveOverlap(PricePlan pricePlan, UUID excludedPricePlanId) {
        if (!Boolean.TRUE.equals(pricePlan.getIsActive())) {
            return;
        }

        if (pricePlanPortOut.existsActiveOverlapInOrganization(
                pricePlan.getOrganizationId(),
                pricePlan.getAppliesTo(),
                pricePlan.getEffectiveFrom(),
                pricePlan.getEffectiveTo(),
                excludedPricePlanId
        )) {
            throw new ConflictException("Active price plan effective period overlaps with another active price plan");
        }
    }

    private String normalizeKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        return keyword.trim();
    }

    private void notifyPricePlanChanged(PricePlan pricePlan, String title) {
        if (pricePlan.getLifecycleStatus() == CatalogLifecycleStatus.DRAFT || notificationPortIn == null) {
            return;
        }
        notificationPortIn.sendBroadcastWebNotification(new BroadcastNotificationCommand(
                true,
                null,
                null,
                null,
                NotificationType.PRICE_PLAN_CHANGED,
                title,
                "Bảng giá " + pricePlan.getName() + " vừa có thay đổi.",
                null,
                "catalog",
                "price_plans",
                pricePlan.getPricePlanId()
        ));
    }

    private PricePlan lockWritablePricePlan(UUID id) {
        currentAccountPortIn.requirePermission(READ);
        UUID organizationId = pricePlanPortOut.findOrganizationIdById(id)
                .orElseThrow(() -> new NotFoundException("PricePlan not found"));
        catalogAccessGuard.ensureWritable(organizationId);
        PricePlan item = pricePlanPortOut.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("PricePlan not found"));
        if (!organizationId.equals(item.getOrganizationId())) {
            throw new ConflictException("Cấu hình đã thay đổi phạm vi. Hãy tải lại trước khi tiếp tục.");
        }
        return item;
    }
}
