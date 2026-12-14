import type { RevisionKind } from "../api/catalogRevisionApi";
export const revisionLabels: Record<RevisionKind, string> = {
  PRICE_PLAN: "Kế hoạch giá", PRICE_RULE: "Quy tắc giá", TICKET_TYPE: "Loại vé", VEHICLE_TYPE: "Loại phương tiện", VOUCHER: "Voucher", CARD_TYPE: "Loại thẻ",
};
export type RevisionField = { key: string; label: string; type?: "date" | "datetime-local" | "time" | "number" | "boolean"; options?: { value: string; label: string }[] };
const common: RevisionField[] = [{ key: "code", label: "Mã" }, { key: "name", label: "Tên" }, { key: "description", label: "Mô tả" }];
export const revisionFields: Record<RevisionKind, RevisionField[]> = {
  PRICE_PLAN: [...common, { key: "effectiveFrom", label: "Hiệu lực từ", type: "date" }, { key: "effectiveTo", label: "Hiệu lực đến", type: "date" }],
  PRICE_RULE: [
    { key: "ruleName", label: "Tên quy tắc" }, { key: "timeFrom", label: "Giờ bắt đầu", type: "time" }, { key: "timeTo", label: "Giờ kết thúc", type: "time" },
    { key: "basePrice", label: "Giá", type: "number" }, { key: "unit", label: "Đơn vị tính", options: [{ value: "TURN", label: "Theo lượt" }, { value: "DAY", label: "Theo ngày" }, { value: "MONTH", label: "Theo tháng" }] },
    { key: "lostCardFee", label: "Phí mất thẻ", type: "number" }, { key: "priority", label: "Ưu tiên", type: "number" },
  ],
  TICKET_TYPE: common, VEHICLE_TYPE: common,
  CARD_TYPE: [...common, { key: "isReturnRequired", label: "Yêu cầu trả thẻ", type: "boolean" }],
  VOUCHER: [...common,
    { key: "discountType", label: "Loại giảm giá", options: [{ value: "PERCENTAGE", label: "Phần trăm" }, { value: "FIXED_AMOUNT", label: "Số tiền" }] },
    { key: "discountValue", label: "Mức giảm", type: "number" }, { key: "maxDiscountAmount", label: "Giảm tối đa", type: "number" },
    { key: "minimumSubscriptionAmount", label: "Giá trị đơn tối thiểu", type: "number" }, { key: "maxRedemptions", label: "Tổng lượt sử dụng tối đa", type: "number" },
    { key: "maxRedemptionsPerCustomer", label: "Lượt tối đa mỗi khách", type: "number" }, { key: "validFrom", label: "Hiệu lực từ", type: "datetime-local" }, { key: "validTo", label: "Hiệu lực đến", type: "datetime-local" },
    { key: "showOnDashboard", label: "Hiện tại tổng quan khách hàng", type: "boolean" }, { key: "showOnSubscriptionPage", label: "Hiện tại trang đăng ký vé", type: "boolean" },
    { key: "bannerTitle", label: "Tiêu đề quảng bá" }, { key: "bannerDescription", label: "Nội dung quảng bá" }, { key: "bannerPriority", label: "Ưu tiên quảng bá", type: "number" },
  ],
};
