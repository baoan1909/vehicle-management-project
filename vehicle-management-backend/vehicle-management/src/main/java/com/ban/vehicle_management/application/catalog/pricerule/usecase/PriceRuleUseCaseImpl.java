package com.ban.vehicle_management.application.catalog.pricerule.usecase;

import com.ban.vehicle_management.shared.enumeration.catalog.CatalogRevisionKind;
import com.ban.vehicle_management.domain.catalog.revision.policy.CatalogRevisionPolicy;
import com.ban.vehicle_management.shared.enumeration.catalog.CatalogLifecycleStatus;
import com.ban.vehicle_management.application.catalog.priceplan.port.out.PricePlanPortOut;
import com.ban.vehicle_management.application.catalog.authorization.CatalogAccessGuard;
import com.ban.vehicle_management.application.catalog.tickettype.port.out.TicketTypePortOut;
import com.ban.vehicle_management.application.catalog.vehicletype.port.out.VehicleTypePortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.catalog.pricerule.port.in.PriceRulePortIn;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRulePortOut;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRuleApprovalPortOut;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.shared.enumeration.operations.ApprovalRequestStatus;
import com.ban.vehicle_management.shared.utils.DateTimeUtils;
import com.ban.vehicle_management.shared.utils.TextValidationUtils;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import com.ban.vehicle_management.application.notification.notification.model.BroadcastNotificationCommand;
import com.ban.vehicle_management.application.notification.notification.model.NotificationRecipientCriteria;
import com.ban.vehicle_management.application.iam.organization.port.out.OrganizationPortOut;
import com.ban.vehicle_management.application.notification.notification.port.in.NotificationPortIn;
import com.ban.vehicle_management.domain.catalog.priceplan.model.PricePlan;
import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.catalog.pricerule.policy.PriceRulePolicy;
import com.ban.vehicle_management.domain.catalog.tickettype.model.TicketType;
import com.ban.vehicle_management.shared.enumeration.catalog.PricePlanAppliesTo;
import com.ban.vehicle_management.shared.enumeration.catalog.PriceRuleUnit;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PriceRuleUseCaseImpl implements PriceRulePortIn {

    @Override
    @Transactional
    public int initializePriceRuleDrafts(UUID parkingLotId) {
        currentAccountPortIn.requirePermission(CREATE);
        if (parkingLotId == null) {
            throw new BadRequestException("parkingLotId is required to initialize price rule drafts");
        }
        UUID organizationId = catalogAccessGuard.writableOrganizationId(parkingLotId);
        if (pricePlanPortOut.findAll(true, null, DateTimeUtils.toVietnamLocalDate(Instant.now()), null, Set.of(organizationId)).isEmpty()) {
            throw new ConflictException("Partner Admin cần xuất bản kế hoạch giá đang hiệu lực trước khi lập quy tắc giá");
        }
        return priceRulePortOut.initializeDraftsFromInternalCatalog(organizationId, parkingLotId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PriceRule> getPriceRules(
            UUID parkingLotId,
            UUID pricePlanId,
            UUID vehicleTypeId,
            UUID ticketTypeId,
            Boolean isActive,
            String keyword,
            CatalogLifecycleStatus lifecycleStatus
    ) {
        return getPriceRules(parkingLotId, pricePlanId, vehicleTypeId, ticketTypeId, isActive, keyword).stream()
                .filter(item -> lifecycleStatus == null || item.getLifecycleStatus() == lifecycleStatus)
                .toList();
    }

    private static final String CREATE = "PRICE_RULE_CREATE_ALL";
    private static final String READ = "PRICE_RULE_READ_ALL";
    private static final String UPDATE = "PRICE_RULE_UPDATE_ALL";
    private static final String DELETE = "PRICE_RULE_DELETE_ALL";

    private static final String DAILY_TICKET_CODE = "DAILY";
    private static final Set<String> CUSTOMER_TICKET_CODES = Set.of("MONTHLY", "QUARTERLY", "YEARLY", "FREE");

    private final PriceRulePortOut priceRulePortOut;
    private final PriceRuleApprovalPortOut approvalPortOut;
    private final PricePlanPortOut pricePlanPortOut;
    private final VehicleTypePortOut vehicleTypePortOut;
    private final TicketTypePortOut ticketTypePortOut;
    private final CurrentAccountPortIn currentAccountPortIn;
    private final CatalogAccessGuard catalogAccessGuard;
    private final NotificationPortIn notificationPortIn;
    private final OrganizationPortOut organizationPortOut;
    private final com.ban.vehicle_management.application.catalog.revision.mapper.CatalogRevisionTransferMapper revisionMapper;
    private final PriceRulePolicy priceRulePolicy = new PriceRulePolicy();

    public PriceRuleUseCaseImpl(
            PriceRulePortOut priceRulePortOut,
            PricePlanPortOut pricePlanPortOut,
            NotificationPortIn notificationPortIn,
            OrganizationPortOut organizationPortOut,
            VehicleTypePortOut vehicleTypePortOut,
            TicketTypePortOut ticketTypePortOut,
            CurrentAccountPortIn currentAccountPortIn,
            CatalogAccessGuard catalogAccessGuard,
            PriceRuleApprovalPortOut approvalPortOut,
            com.ban.vehicle_management.application.catalog.revision.mapper.CatalogRevisionTransferMapper revisionMapper
    ) {
        this.priceRulePortOut = priceRulePortOut;
        this.pricePlanPortOut = pricePlanPortOut;
        this.notificationPortIn = notificationPortIn;
        this.organizationPortOut = organizationPortOut;
        this.vehicleTypePortOut = vehicleTypePortOut;
        this.ticketTypePortOut = ticketTypePortOut;
        this.currentAccountPortIn = currentAccountPortIn;
        this.catalogAccessGuard = catalogAccessGuard;
        this.approvalPortOut = approvalPortOut;
        this.revisionMapper = revisionMapper;
    }

    @Override
    @Transactional
    public PriceRule createPriceRule(PriceRule priceRule) {
        currentAccountPortIn.requirePermission(CREATE);
        if (priceRule.getParkingLotId() == null) {
            throw new BadRequestException("parkingLotId is required for a price rule");
        }
        priceRule.setLifecycleStatus(CatalogLifecycleStatus.DRAFT);
        priceRulePolicy.initialize(priceRule);
        priceRule.setOrganizationId(catalogAccessGuard.writableOrganizationId(priceRule.getParkingLotId()));

        PricePlan pricePlan = getPricePlan(priceRule.getPricePlanId(), true);
        validateSameOrganization(priceRule.getOrganizationId(), pricePlan.getOrganizationId());
        validateVehicleType(priceRule.getVehicleTypeId(), priceRule.getOrganizationId(), false);

        TicketType ticketType = getTicketType(priceRule.getTicketTypeId(), false);
        if (ticketType != null) {
            validateSameOrganization(priceRule.getOrganizationId(), ticketType.getOrganizationId());
        }
        validateByPricePlanType(pricePlan, priceRule, ticketType, null);

        priceRule.setPriceRuleId(UUID.randomUUID());
        return priceRulePortOut.save(priceRule);
    }

    @Override
    @Transactional(readOnly = true)
    public PriceRule getPriceRuleById(UUID priceRuleId) {
        currentAccountPortIn.requirePermission(READ);
        PriceRule rule = priceRulePortOut.findById(priceRuleId)
                .orElseThrow(() -> new NotFoundException("Price rule not found"));
        catalogAccessGuard.ensureReadable(rule.getOrganizationId(), rule.getParkingLotId());
        return rule;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PriceRule> getPriceRules(
            UUID parkingLotId,
            UUID pricePlanId,
            UUID vehicleTypeId,
            UUID ticketTypeId,
            Boolean isActive,
            String keyword
    ) {
        currentAccountPortIn.requirePermission(READ);
        if (parkingLotId != null) {
            catalogAccessGuard.ensureReadableParkingLot(parkingLotId);
        }
        return priceRulePortOut.findAll(
                parkingLotId,
                pricePlanId,
                vehicleTypeId,
                ticketTypeId,
                isActive,
                normalizeKeyword(keyword),
                catalogAccessGuard.visibleParkingLotIds()
        );
    }

    @Override
    @Transactional
    public PriceRule updatePriceRule(UUID priceRuleId, PriceRule priceRule) {
        currentAccountPortIn.requirePermission(UPDATE);
        PriceRule existingPriceRule = lockWritablePriceRule(priceRuleId);
        ensureParkingLotScoped(existingPriceRule);
        catalogAccessGuard.ensureWritable(
                existingPriceRule.getOrganizationId(), existingPriceRule.getParkingLotId());

        ensureDraftCanBeChanged(existingPriceRule);

        if (existingPriceRule.getLifecycleStatus() == CatalogLifecycleStatus.ACTIVE) {
            throw new ConflictException("Quy tắc giá đang áp dụng không thể chỉnh sửa. Hãy tạo bản nháp mới để thay đổi giá.");
        }

        if (priceRulePortOut.hasUsage(priceRuleId)) {
            throw new ConflictException("Used price rule cannot be updated; create a new price rule instead");
        }

        existingPriceRule.setVehicleTypeId(priceRule.getVehicleTypeId());
        existingPriceRule.setTicketTypeId(priceRule.getTicketTypeId());
        existingPriceRule.setRuleName(priceRule.getRuleName());
        existingPriceRule.setTimeFrom(priceRule.getTimeFrom());
        existingPriceRule.setTimeTo(priceRule.getTimeTo());
        existingPriceRule.setBasePrice(priceRule.getBasePrice());
        existingPriceRule.setUnit(priceRule.getUnit());
        existingPriceRule.setLostCardFee(priceRule.getLostCardFee());
        existingPriceRule.setPriority(priceRule.getPriority());

        priceRulePolicy.initialize(existingPriceRule);

        PricePlan pricePlan = getPricePlan(existingPriceRule.getPricePlanId(), true);
        validateSameOrganization(existingPriceRule.getOrganizationId(), pricePlan.getOrganizationId());
        validateVehicleType(existingPriceRule.getVehicleTypeId(), existingPriceRule.getOrganizationId(), Boolean.TRUE.equals(existingPriceRule.getIsActive()));

        TicketType ticketType = getTicketType(existingPriceRule.getTicketTypeId(), Boolean.TRUE.equals(existingPriceRule.getIsActive()));
        if (ticketType != null) {
            validateSameOrganization(existingPriceRule.getOrganizationId(), ticketType.getOrganizationId());
        }
        validateByPricePlanType(pricePlan, existingPriceRule, ticketType, priceRuleId);

        PriceRule savedPriceRule = priceRulePortOut.save(existingPriceRule);
        replacePendingApprovalAfterEdit(savedPriceRule);
        notifyPriceRuleChanged(savedPriceRule, "Giá vé được cập nhật");
        return savedPriceRule;
    }

    @Override
    @Transactional
    public void deletePriceRule(UUID priceRuleId) {
        currentAccountPortIn.requirePermission(DELETE);
        PriceRule existingPriceRule = lockWritablePriceRule(priceRuleId);
        ensureParkingLotScoped(existingPriceRule);
        catalogAccessGuard.ensureWritable(
                existingPriceRule.getOrganizationId(), existingPriceRule.getParkingLotId());

        ensureDraftCanBeChanged(existingPriceRule);

        if (approvalPortOut.findLatest(priceRuleId).filter(request -> request.getStatus() == ApprovalRequestStatus.PENDING).isPresent()) {
            throw new ConflictException("Quy tắc giá đang chờ duyệt; không thể bỏ bản nháp đã gửi");
        }

        if (existingPriceRule.getLifecycleStatus() == CatalogLifecycleStatus.INACTIVE) {
            return;
        }

        priceRulePolicy.deactivate(existingPriceRule);
        PriceRule savedPriceRule = priceRulePortOut.save(existingPriceRule);
        notifyPriceRuleChanged(savedPriceRule, "Giá vé ngừng áp dụng");
    }

    @Override
    @Transactional
    public PriceRule activatePriceRule(UUID priceRuleId) {
        currentAccountPortIn.requirePermission(UPDATE);
        currentAccountPortIn.requirePermission("PARKING_SCOPE_PARTNER");
        PriceRule existingPriceRule = lockWritablePriceRule(priceRuleId);
        ensureParkingLotScoped(existingPriceRule);
        catalogAccessGuard.ensureWritable(
                existingPriceRule.getOrganizationId(), existingPriceRule.getParkingLotId());

        if (approvalPortOut.findLatest(priceRuleId).filter(request -> request.getStatus() == ApprovalRequestStatus.PENDING).isPresent()) {
            throw new ConflictException("Quy tắc giá đang chờ duyệt; hãy dùng thao tác Duyệt và xuất bản");
        }
        return publishLockedPriceRule(existingPriceRule);
    }

    @Override
    @Transactional
    public PriceRule applyRevision(UUID sourceId, PriceRule changes, ApprovalRequest approval) {
        currentAccountPortIn.requirePermission(UPDATE);
        currentAccountPortIn.requirePermission("PARKING_SCOPE_PARTNER");
        CatalogRevisionPolicy.requireTarget(
                approval, CatalogRevisionKind.PRICE_RULE, sourceId);
        PriceRule source = lockWritablePriceRule(sourceId);
        if (source.getLifecycleStatus() != CatalogLifecycleStatus.ACTIVE) {
            throw new ConflictException("Quy tắc giá gốc đã thay đổi. Hãy tải lại danh sách.");
        }
        PriceRule replacement = revisionMapper.replacement(source, UUID.randomUUID());
        revisionMapper.applyRuleFields(changes, replacement);
        priceRulePolicy.initialize(replacement);
        // Keep the old financial values and identifier for existing parking/subscription history.
        // Both writes roll back if validation or publication of the replacement fails.
        source.setLifecycleStatus(CatalogLifecycleStatus.INACTIVE);
        priceRulePortOut.save(source);
        return publishLockedPriceRule(replacement);
    }

    private PriceRule publishLockedPriceRule(PriceRule existingPriceRule) {
        UUID priceRuleId = existingPriceRule.getPriceRuleId();

        priceRulePolicy.activate(existingPriceRule);

        PricePlan pricePlan = getPricePlan(existingPriceRule.getPricePlanId(), Boolean.TRUE.equals(existingPriceRule.getIsActive()));
        validateSameOrganization(existingPriceRule.getOrganizationId(), pricePlan.getOrganizationId());
        validateVehicleType(existingPriceRule.getVehicleTypeId(), existingPriceRule.getOrganizationId(), Boolean.TRUE.equals(existingPriceRule.getIsActive()));

        TicketType ticketType = getTicketType(existingPriceRule.getTicketTypeId(), Boolean.TRUE.equals(existingPriceRule.getIsActive()));
        if (ticketType != null) {
            validateSameOrganization(existingPriceRule.getOrganizationId(), ticketType.getOrganizationId());
        }
        validateByPricePlanType(pricePlan, existingPriceRule, ticketType, priceRuleId);

        PriceRule savedPriceRule = priceRulePortOut.save(existingPriceRule);
        notifyPriceRuleChanged(savedPriceRule, "Giá vé được kích hoạt");
        return savedPriceRule;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApprovalRequest> getPriceRuleApprovals(UUID parkingLotId) {
        Set<UUID> ruleIds = getPriceRules(parkingLotId, null, null, null, null, null).stream()
                .map(PriceRule::getPriceRuleId).collect(Collectors.toSet());
        return approvalPortOut.findLatestForRules(ruleIds);
    }

    @Override
    @Transactional
    public ApprovalRequest submitPriceRule(UUID priceRuleId) {
        currentAccountPortIn.requirePermission(UPDATE);
        currentAccountPortIn.requirePermission("PARKING_SCOPE_ASSIGNED");
        if (currentAccountPortIn.hasPermission("PARKING_SCOPE_PARTNER")) {
            throw new org.springframework.security.access.AccessDeniedException("Partner Admin dùng thao tác Xuất bản hoặc Duyệt và xuất bản quy tắc giá");
        }
        PriceRule rule = lockWritablePriceRule(priceRuleId);
        if (rule.getLifecycleStatus() != CatalogLifecycleStatus.DRAFT) {
            throw new ConflictException("Chỉ quy tắc giá nháp mới có thể gửi duyệt");
        }
        Optional<ApprovalRequest> latest = approvalPortOut.findLatest(priceRuleId);
        if (latest.isPresent() && latest.get().getStatus() == ApprovalRequestStatus.PENDING) return latest.get();
        PricePlan plan = getPricePlan(rule.getPricePlanId(), true);
        validateSameOrganization(rule.getOrganizationId(), plan.getOrganizationId());
        validateVehicleType(rule.getVehicleTypeId(), rule.getOrganizationId(), true);
        TicketType ticket = getTicketType(rule.getTicketTypeId(), true);
        if (ticket != null) validateSameOrganization(rule.getOrganizationId(), ticket.getOrganizationId());
        priceRulePolicy.initialize(rule);
        validateByPricePlanType(plan, rule, ticket, rule.getPriceRuleId());
        return createPendingApproval(rule, currentAccountPortIn.getCurrentAccountIdOrThrow());
    }

    private ApprovalRequest createPendingApproval(PriceRule rule, UUID requestedBy) {
        ApprovalRequest request = new ApprovalRequest();
        request.setApprovalRequestId(UUID.randomUUID());
        request.setRequestType(PriceRuleApprovalPortOut.REQUEST_TYPE);
        request.setTargetSchema("catalog");
        request.setTargetTable("price_rules");
        request.setTargetId(rule.getPriceRuleId());
        request.setStatus(ApprovalRequestStatus.PENDING);
        request.setRequestedBy(requestedBy);
        request.setCreatedAt(Instant.now());
        request.setRequestData(Map.of("parkingLotId", rule.getParkingLotId().toString(), "organizationId", rule.getOrganizationId().toString()));
        return approvalPortOut.save(request);
    }

    private void replacePendingApprovalAfterEdit(PriceRule rule) {
        approvalPortOut.findLatest(rule.getPriceRuleId())
                .filter(request -> request.getStatus() == ApprovalRequestStatus.PENDING)
                .ifPresent(previous -> {
                    previous.setStatus(ApprovalRequestStatus.CANCELLED);
                    previous.setNote("Đã thay thế bằng bản chờ duyệt mới sau khi chỉnh sửa nội dung");
                    approvalPortOut.save(previous);
                    createPendingApproval(rule, previous.getRequestedBy());
                });
    }

    @Override
    @Transactional
    public ApprovalRequest reviewPriceRule(UUID priceRuleId, UUID approvalRequestId, boolean approve, String note) {
        currentAccountPortIn.requirePermission(UPDATE);
        currentAccountPortIn.requirePermission("PARKING_SCOPE_PARTNER");
        PriceRule rule = lockWritablePriceRule(priceRuleId);
        ApprovalRequest request = approvalPortOut.findLatest(priceRuleId)
                .orElseThrow(() -> new ConflictException("Quy tắc giá chưa được gửi duyệt"));
        if (!request.getApprovalRequestId().equals(approvalRequestId)) {
            throw new ConflictException("Bản chờ duyệt đã thay đổi. Hãy tải lại và kiểm tra nội dung mới nhất trước khi duyệt hoặc từ chối.");
        }
        ApprovalRequestStatus decision = approve ? ApprovalRequestStatus.APPROVED : ApprovalRequestStatus.REJECTED;
        if (request.getStatus() == decision) return request;
        if (request.getStatus() != ApprovalRequestStatus.PENDING) {
            throw new ConflictException("Yêu cầu phê duyệt đã được xử lý");
        }
        String decisionNote = approve && (note == null || note.isBlank()) ? null
                : TextValidationUtils.normalizeRequiredText(note, "note", 2000);
        if (approve) publishLockedPriceRule(rule);
        return decideApproval(request, approve, decisionNote);
    }

    private ApprovalRequest decideApproval(ApprovalRequest request, boolean approve, String note) {
        request.setStatus(approve ? ApprovalRequestStatus.APPROVED : ApprovalRequestStatus.REJECTED);
        request.setApprovedBy(currentAccountPortIn.getCurrentAccountIdOrThrow());
        request.setApprovedAt(Instant.now());
        request.setNote(note);
        return approvalPortOut.save(request);
    }

    private PriceRule lockWritablePriceRule(UUID priceRuleId) {
        currentAccountPortIn.requirePermission(READ);
        var scope = priceRulePortOut.findScopeById(priceRuleId)
                .orElseThrow(() -> new NotFoundException("Price rule not found"));
        ensureParkingLotScoped(scope.parkingLotId());
        // Match catalog mutation order: authorize and lock the organization,
        // then lock/reload the rule before checking workflow state.
        catalogAccessGuard.ensureWritable(scope.organizationId(), scope.parkingLotId());
        PriceRule rule = priceRulePortOut.findByIdForUpdate(priceRuleId)
                .orElseThrow(() -> new NotFoundException("Price rule not found"));
        ensureParkingLotScoped(rule);
        catalogAccessGuard.ensureWritable(rule.getOrganizationId(), rule.getParkingLotId());
        return rule;
    }

    private void ensureDraftCanBeChanged(PriceRule rule) {
        if (!currentAccountPortIn.hasPermission("PARKING_SCOPE_PARTNER") && rule.getLifecycleStatus() != CatalogLifecycleStatus.DRAFT) {
            throw new org.springframework.security.access.AccessDeniedException("Manager chỉ được chỉnh sửa quy tắc giá nháp; hãy gửi Partner Admin phê duyệt");
        }
    }

    private PricePlan getPricePlan(UUID pricePlanId, boolean requireActive) {
        PricePlan pricePlan = pricePlanPortOut.findById(pricePlanId)
                .orElseThrow(() -> new NotFoundException("Price plan not found"));

        if (requireActive && !Boolean.TRUE.equals(pricePlan.getIsActive())) {
            throw new ConflictException("Partner Admin cần xuất bản kế hoạch giá trước khi lập hoặc xuất bản quy tắc giá");
        }
        var today = DateTimeUtils.toVietnamLocalDate(Instant.now());
        if (requireActive && (pricePlan.getEffectiveFrom() == null || pricePlan.getEffectiveFrom().isAfter(today)
                || (pricePlan.getEffectiveTo() != null && pricePlan.getEffectiveTo().isBefore(today)))) {
            throw new ConflictException("Kế hoạch giá chưa đến ngày hiệu lực hoặc đã hết hiệu lực");
        }

        return pricePlan;
    }

    private void validateVehicleType(UUID vehicleTypeId, UUID organizationId, boolean requireActive) {
        var vehicleType = vehicleTypePortOut.findById(vehicleTypeId)
                .orElseThrow(() -> new NotFoundException("Active vehicle type not found"));
        if (requireActive && !Boolean.TRUE.equals(vehicleType.getIsActive())) {
            throw new NotFoundException("Active vehicle type not found");
        }
        validateSameOrganization(organizationId, vehicleType.getOrganizationId());
    }

    private TicketType getTicketType(UUID ticketTypeId, boolean requireActive) {
        if (ticketTypeId == null) {
            return null;
        }

        return ticketTypePortOut.findById(ticketTypeId)
                .filter(ticketType -> !requireActive || ticketType.getStatus() == com.ban.vehicle_management.shared.enumeration.catalog.TicketTypeStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("Active ticket type not found"));
    }

    private void validateSameOrganization(UUID expected, UUID actual) {
        if (expected == null || !expected.equals(actual)) {
            throw new BadRequestException("Catalog references must belong to the same Partner");
        }
    }

    private void validateByPricePlanType(
            PricePlan pricePlan,
            PriceRule priceRule,
            TicketType ticketType,
            UUID excludedPriceRuleId
    ) {
        validateWholeSecondTime(priceRule);

        if (pricePlan.getAppliesTo() == PricePlanAppliesTo.VISITOR) {
            validateVisitorRule(priceRule, ticketType, excludedPriceRuleId);
            return;
        }

        if (pricePlan.getAppliesTo() == PricePlanAppliesTo.CUSTOMER) {
            validateCustomerRule(priceRule, ticketType, excludedPriceRuleId);
            return;
        }

        throw new BadRequestException("Price rule for ALL price plan is not supported");
    }

    private void validateVisitorRule(
            PriceRule priceRule,
            TicketType ticketType,
            UUID excludedPriceRuleId
    ) {
        if (ticketType == null) {
            throw new BadRequestException("Visitor price rule must have ticketTypeId");
        }

        if (!DAILY_TICKET_CODE.equals(ticketType.getCode())) {
            throw new BadRequestException("Visitor price rule only accepts DAILY ticket type");
        }

        if (priceRule.getTimeFrom() == null || priceRule.getTimeTo() == null) {
            throw new BadRequestException("Visitor price rule must have timeFrom and timeTo");
        }

        if (priceRule.getUnit() != PriceRuleUnit.TURN && priceRule.getUnit() != PriceRuleUnit.DAY) {
            throw new BadRequestException("Visitor price rule unit must be TURN or DAY");
        }

        if (Boolean.TRUE.equals(priceRule.getIsActive())
                && priceRulePortOut.existsActiveVisitorTimeOverlap(
                priceRule.getParkingLotId(),
                priceRule.getPricePlanId(),
                priceRule.getVehicleTypeId(),
                priceRule.getTicketTypeId(),
                priceRule.getTimeFrom(),
                priceRule.getTimeTo(),
                excludedPriceRuleId
        )) {
            throw new ConflictException("Visitor price rule time range overlaps with another active rule");
        }
    }

    private void validateCustomerRule(
            PriceRule priceRule,
            TicketType ticketType,
            UUID excludedPriceRuleId
    ) {
        if (ticketType == null) {
            throw new BadRequestException("Customer price rule must have ticketTypeId");
        }

        if (!CUSTOMER_TICKET_CODES.contains(ticketType.getCode())) {
            throw new BadRequestException("Customer price rule only accepts MONTHLY, QUARTERLY, YEARLY or FREE ticket type");
        }

        if (priceRule.getTimeFrom() != null || priceRule.getTimeTo() != null) {
            throw new BadRequestException("Customer price rule must not have timeFrom or timeTo");
        }

        if (priceRule.getUnit() != PriceRuleUnit.MONTH) {
            throw new BadRequestException("Customer price rule unit must be MONTH");
        }

        if (Boolean.TRUE.equals(priceRule.getIsActive())
                && priceRulePortOut.existsActiveCustomerRule(
                priceRule.getParkingLotId(),
                priceRule.getPricePlanId(),
                priceRule.getVehicleTypeId(),
                priceRule.getTicketTypeId(),
                excludedPriceRuleId
        )) {
            throw new ConflictException("Customer price rule already exists for this price plan, vehicle type and ticket type");
        }
    }

    private void validateWholeSecondTime(PriceRule priceRule) {
        validateWholeSecond(priceRule.getTimeFrom(), "timeFrom");
        validateWholeSecond(priceRule.getTimeTo(), "timeTo");
    }

    private void ensureParkingLotScoped(PriceRule priceRule) {
        ensureParkingLotScoped(priceRule.getParkingLotId());
    }
    private void ensureParkingLotScoped(UUID parkingLotId) {
        if (parkingLotId == null) {
            throw new ConflictException("Legacy Partner price rule is read-only");
        }
    }

    private void validateWholeSecond(LocalTime time, String fieldName) {
        if (time != null && time.getNano() != 0) {
            throw new BadRequestException(fieldName + " must not contain milliseconds or nanoseconds");
        }
    }

    private String normalizeKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        return keyword.trim();
    }

    private void notifyPriceRuleChanged(PriceRule priceRule, String title) {
        if (priceRule.getLifecycleStatus() == CatalogLifecycleStatus.DRAFT || notificationPortIn == null) {
            return;
        }
        Set<UUID> recipients = new java.util.HashSet<>(organizationPortOut
                .findActiveOperationalAccountIdsByParkingLotId(priceRule.getParkingLotId()));
        recipients.addAll(organizationPortOut.findActiveAccountIdsByParkingLotIdWithPermissions(
                priceRule.getParkingLotId(), Set.of("PARKING_SCOPE_PARTNER")));
        if (recipients.isEmpty()) return;
        notificationPortIn.sendBroadcastWebNotification(new BroadcastNotificationCommand(
                false,
                Set.of(),
                recipients,
                null,
                NotificationType.PRICE_RULE_CHANGED,
                title,
                "Quy tắc giá " + priceRule.getRuleName() + " vừa có thay đổi.",
                null,
                "catalog",
                "price_rules",
                priceRule.getPriceRuleId(),
                new NotificationRecipientCriteria(true, Set.of(), Set.of(), true)
        ));
    }
}
