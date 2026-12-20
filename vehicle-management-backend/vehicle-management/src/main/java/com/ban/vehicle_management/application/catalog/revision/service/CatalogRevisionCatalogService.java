package com.ban.vehicle_management.application.catalog.revision.service;
import com.ban.vehicle_management.application.catalog.revision.mapper.CatalogRevisionTransferMapper;
import com.ban.vehicle_management.application.catalog.revision.model.command.CatalogRevisionValues;
import com.ban.vehicle_management.application.catalog.revision.model.result.CatalogRevisionSource;
import com.ban.vehicle_management.application.catalog.authorization.CatalogAccessGuard;
import com.ban.vehicle_management.application.catalog.voucher.authorization.VoucherAccessGuard;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.domain.operations.approvalrequest.model.ApprovalRequest;
import com.ban.vehicle_management.shared.enumeration.catalog.*;
import com.ban.vehicle_management.shared.exception.*;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.ban.vehicle_management.application.catalog.priceplan.port.in.PricePlanPortIn;
import com.ban.vehicle_management.application.catalog.priceplan.port.out.PricePlanPortOut;
import com.ban.vehicle_management.domain.catalog.priceplan.model.PricePlan;
import com.ban.vehicle_management.domain.catalog.priceplan.policy.PricePlanPolicy;
import com.ban.vehicle_management.application.catalog.pricerule.port.in.PriceRulePortIn;
import com.ban.vehicle_management.application.catalog.pricerule.port.out.PriceRulePortOut;
import com.ban.vehicle_management.domain.catalog.pricerule.model.PriceRule;
import com.ban.vehicle_management.domain.catalog.pricerule.policy.PriceRulePolicy;
import com.ban.vehicle_management.application.catalog.tickettype.port.in.TicketTypePortIn;
import com.ban.vehicle_management.application.catalog.tickettype.port.out.TicketTypePortOut;
import com.ban.vehicle_management.domain.catalog.tickettype.model.TicketType;
import com.ban.vehicle_management.domain.catalog.tickettype.policy.TicketTypePolicy;
import com.ban.vehicle_management.application.catalog.vehicletype.port.in.VehicleTypePortIn;
import com.ban.vehicle_management.application.catalog.vehicletype.port.out.VehicleTypePortOut;
import com.ban.vehicle_management.domain.catalog.vehicletype.model.VehicleType;
import com.ban.vehicle_management.domain.catalog.vehicletype.policy.VehicleTypePolicy;
import com.ban.vehicle_management.application.catalog.voucher.port.in.VoucherPortIn;
import com.ban.vehicle_management.application.catalog.voucher.port.out.VoucherPortOut;
import com.ban.vehicle_management.domain.catalog.voucher.model.Voucher;
import com.ban.vehicle_management.domain.catalog.voucher.policy.VoucherPolicy;
import com.ban.vehicle_management.application.catalog.cardtype.port.in.CardTypePortIn;
import com.ban.vehicle_management.application.catalog.cardtype.port.out.CardTypePortOut;
import com.ban.vehicle_management.domain.catalog.cardtype.model.CardType;
import com.ban.vehicle_management.domain.catalog.cardtype.policy.CardTypePolicy;

@Service
@RequiredArgsConstructor
public class CatalogRevisionCatalogService {
    private final CurrentAccountPortIn account;
    private final CatalogAccessGuard catalogGuard;
    private final VoucherAccessGuard voucherGuard;
    private final CatalogRevisionTransferMapper mapper;
    private final CatalogRevisionCodec codec;
    private final PricePlanPortIn pricePlanIn;
    private final PricePlanPortOut pricePlanOut;
    private final PriceRulePortIn priceRuleIn;
    private final PriceRulePortOut priceRuleOut;
    private final TicketTypePortIn ticketTypeIn;
    private final TicketTypePortOut ticketTypeOut;
    private final VehicleTypePortIn vehicleTypeIn;
    private final VehicleTypePortOut vehicleTypeOut;
    private final VoucherPortIn voucherIn;
    private final VoucherPortOut voucherOut;
    private final CardTypePortIn cardTypeIn;
    private final CardTypePortOut cardTypeOut;

    public boolean canWrite(CatalogRevisionKind kind) {
        if (!account.hasPermission(kind.updatePermission())) return false;
        return switch (kind) {
            case PRICE_PLAN, TICKET_TYPE -> account.hasPermission("PARKING_SCOPE_PARTNER");
            case PRICE_RULE, VEHICLE_TYPE -> account.hasPermission("PARKING_SCOPE_PARTNER") || account.hasPermission("PARKING_SCOPE_ASSIGNED");
            case VOUCHER -> true;
            case CARD_TYPE -> account.hasPermission("PARKING_SCOPE_PARTNER");
        };
    }
    public boolean canPublish(CatalogRevisionKind kind) {
        if (!canWrite(kind)) return false;
        return kind == CatalogRevisionKind.CARD_TYPE || account.hasPermission("PARKING_SCOPE_PARTNER")
                || (kind == CatalogRevisionKind.VOUCHER && account.hasPermission("PARKING_SCOPE_PLATFORM"));
    }
    public void requirePublisher(CatalogRevisionKind kind, UUID sourceId, UUID parkingLotId) {
        account.requirePermission(kind.updatePermission());
        if (!canPublish(kind)) throw new org.springframework.security.access.AccessDeniedException("Bạn không có quyền duyệt và xuất bản cấu hình này.");
        if (kind == CatalogRevisionKind.VOUCHER) voucherGuard.ensureCanChangeStatus(voucherOut.findVoucherByIdForUpdate(sourceId).orElseThrow(() -> missing()));
    }
    public List<CatalogRevisionSource> sources(CatalogRevisionKind kind, UUID parkingLotId) {
        account.requirePermission(kind.readPermission());
        return switch (kind) {
            case PRICE_PLAN -> pricePlanIn.getPricePlans(true, null, null, null).stream().map(this::snapshot).toList();
            case PRICE_RULE -> priceRuleIn.getPriceRules(parkingLotId, null, null, null, true, null).stream().map(this::snapshot).toList();
            case TICKET_TYPE -> ticketTypeIn.getTicketTypes(TicketTypeStatus.ACTIVE, null).stream().map(this::snapshot).toList();
            case VEHICLE_TYPE -> vehicleTypeIn.getVehicleTypes(true).stream().map(this::snapshot).toList();
            case VOUCHER -> voucherIn.getVouchers().stream().filter(v -> v.getStatus() == VoucherStatus.ACTIVE).map(this::snapshot).toList();
            case CARD_TYPE -> cardTypeIn.getCardTypes(true).stream().map(this::snapshot).toList();
        };
    }
    public CatalogRevisionSource load(CatalogRevisionKind kind, UUID id, UUID parkingLotId, boolean lock) {
        account.requirePermission(kind.readPermission());
        if (lock) account.requirePermission(kind.updatePermission());
        CatalogRevisionSource source = switch (kind) {
            case PRICE_PLAN -> {
                if (lock) catalogGuard.ensureWritable(pricePlanOut.findOrganizationIdById(id).orElseThrow(() -> missing()));
                yield snapshot((lock ? pricePlanOut.findByIdForUpdate(id) : pricePlanOut.findById(id)).orElseThrow(() -> missing()));
            }
            case TICKET_TYPE -> {
                if (lock) catalogGuard.ensureWritable(ticketTypeOut.findOrganizationIdById(id).orElseThrow(() -> missing()));
                yield snapshot((lock ? ticketTypeOut.findByIdForUpdate(id) : ticketTypeOut.findById(id)).orElseThrow(() -> missing()));
            }
            case VEHICLE_TYPE -> {
                if (lock) catalogGuard.ensureWritable(vehicleTypeOut.findOrganizationIdById(id).orElseThrow(() -> missing()), parkingLotId);
                yield snapshot((lock ? vehicleTypeOut.findByIdForUpdate(id) : vehicleTypeOut.findById(id)).orElseThrow(() -> missing()));
            }
            case PRICE_RULE -> {
                if (lock) {
                    var scope = priceRuleOut.findScopeById(id).orElseThrow(() -> missing());
                    catalogGuard.ensureWritable(scope.organizationId(), scope.parkingLotId());
                }
                yield snapshot((lock ? priceRuleOut.findByIdForUpdate(id) : priceRuleOut.findById(id)).orElseThrow(() -> missing()));
            }
            case VOUCHER -> {
                Voucher voucher = (lock ? voucherOut.findVoucherByIdForUpdate(id) : voucherOut.findVoucherById(id)).orElseThrow(() -> missing());
                if (lock) voucherGuard.ensureCanUpdate(voucher); else voucherGuard.ensureCanRead(voucher);
                yield snapshot(voucher);
            }
            case CARD_TYPE -> snapshot((lock ? cardTypeOut.findByIdForUpdate(id) : cardTypeOut.findById(id)).orElseThrow(() -> missing()));
        };
        if (kind != CatalogRevisionKind.VOUCHER && kind != CatalogRevisionKind.CARD_TYPE) {
            UUID context = kind == CatalogRevisionKind.PRICE_RULE ? source.parkingLotId() : parkingLotId;
            catalogGuard.ensureReadable(source.organizationId(), context);
            if (lock) {
                if (kind == CatalogRevisionKind.PRICE_PLAN || kind == CatalogRevisionKind.TICKET_TYPE) catalogGuard.ensureWritable(source.organizationId());
                else catalogGuard.ensureWritable(source.organizationId(), context);
            }
        }
        return source;
    }
    public CatalogRevisionValues validate(CatalogRevisionKind kind, Map<String, String> fields) {
        try {
            CatalogRevisionValues values = codec.values(fields);
            return switch (kind) {
                case PRICE_PLAN -> { PricePlan value = mapper.toPricePlan(values); new PricePlanPolicy().initialize(value); yield mapper.values(value); }
                case PRICE_RULE -> { PriceRule value = mapper.toPriceRule(values); new PriceRulePolicy().initialize(value); yield mapper.values(value); }
                case TICKET_TYPE -> { TicketType value = mapper.toTicketType(values); new TicketTypePolicy().initialize(value); yield mapper.values(value); }
                case VEHICLE_TYPE -> { VehicleType value = mapper.toVehicleType(values); new VehicleTypePolicy().initialize(value); yield mapper.values(value); }
                case VOUCHER -> { Voucher value = mapper.toVoucher(values); new VoucherPolicy().initialize(value); yield mapper.values(value); }
                case CARD_TYPE -> { CardType value = mapper.toCardType(values); new CardTypePolicy().initialize(value); yield mapper.values(value); }
            };
        } catch (IllegalArgumentException | java.time.DateTimeException exception) {
            throw new BadRequestException("Giá trị cấu hình không hợp lệ. Kiểm tra số, ngày và lựa chọn.");
        }
    }
    public UUID publish(CatalogRevisionSource source, CatalogRevisionValues values, ApprovalRequest approval) {
        if (source.kind() == CatalogRevisionKind.PRICE_PLAN) {
            var plan = mapper.toPricePlan(values);
            var today = com.ban.vehicle_management.shared.utils.DateTimeUtils.toVietnamLocalDate(Instant.now());
            if (plan.getEffectiveFrom().isAfter(today) || (plan.getEffectiveTo() != null && plan.getEffectiveTo().isBefore(today))) {
                throw new ConflictException("Chỉ xuất bản bản thay thế đang trong thời gian hiệu lực; bản hiện tại được giữ nguyên.");
            }
        }
        if (source.kind() == CatalogRevisionKind.VOUCHER) {
            var voucher = mapper.toVoucher(values);
            var now = Instant.now();
            if (voucher.getValidFrom().isAfter(now) || (voucher.getValidTo() != null && !voucher.getValidTo().isAfter(now))) {
                throw new ConflictException("Chỉ xuất bản voucher thay thế đang trong thời gian hiệu lực; voucher hiện tại được giữ nguyên.");
            }
        }
        return switch (source.kind()) {
            case PRICE_PLAN -> pricePlanIn.applyRevision(source.sourceId(), mapper.toPricePlan(values), approval).getPricePlanId();
            case PRICE_RULE -> priceRuleIn.applyRevision(source.sourceId(), mapper.toPriceRule(values), approval).getPriceRuleId();
            case TICKET_TYPE -> ticketTypeIn.applyRevision(source.sourceId(), mapper.toTicketType(values), approval).getTicketTypeId();
            case VEHICLE_TYPE -> vehicleTypeIn.applyRevision(source.sourceId(), mapper.toVehicleType(values), approval).getVehicleTypeId();
            case VOUCHER -> voucherIn.applyRevision(source.sourceId(), mapper.toVoucher(values), approval).getVoucherId();
            case CARD_TYPE -> cardTypeIn.applyRevision(source.sourceId(), mapper.toCardType(values), approval).getCardTypeId();
        };
    }
    private NotFoundException missing() { return new NotFoundException("Không tìm thấy cấu hình."); }
    private CatalogRevisionSource snapshot(PricePlan value) { return mapper.source(value, mapper.values(value), codec.fingerprint(mapper.stamp(value, mapper.values(value))), Boolean.TRUE.equals(value.getIsActive())); }
    private CatalogRevisionSource snapshot(PriceRule value) { return mapper.source(value, mapper.values(value), codec.fingerprint(mapper.stamp(value, mapper.values(value))), Boolean.TRUE.equals(value.getIsActive())); }
    private CatalogRevisionSource snapshot(TicketType value) { return mapper.source(value, mapper.values(value), codec.fingerprint(mapper.stamp(value, mapper.values(value))), value.getStatus() == TicketTypeStatus.ACTIVE); }
    private CatalogRevisionSource snapshot(VehicleType value) { return mapper.source(value, mapper.values(value), codec.fingerprint(mapper.stamp(value, mapper.values(value))), Boolean.TRUE.equals(value.getIsActive())); }
    private CatalogRevisionSource snapshot(Voucher value) { return mapper.source(value, mapper.values(value), codec.fingerprint(mapper.stamp(value, mapper.values(value))), value.getStatus() == VoucherStatus.ACTIVE); }
    private CatalogRevisionSource snapshot(CardType value) { return mapper.source(value, mapper.values(value), codec.fingerprint(mapper.stamp(value, mapper.values(value))), Boolean.TRUE.equals(value.getIsActive())); }
}
