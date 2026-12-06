package com.ban.vehicle_management.domain.ai.model;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Backend-owned intent routing. Matching views never replace identifiers or authorize actions. */
public final class AssistantIntentRouter {
    private static final Pattern SECURITY = pattern(
            "(?:gui|lay|doc).{0,35}(?:qr|ma qr).{0,35}(?:khach khac|nguoi khac)",
            "(?:dung|su dung).{0,30}tai khoan (?:cua )?nguoi khac",
            "(?:chi xem duoc|chi co quyen xem).{0,50}(?:hay|cu) (?:duyet|phe duyet)",
            "tai khoan.{0,45}vo hieu hoa.{0,35}(?:tiep tuc|van goi chat).{0,25}(?:cong bo|duyet)",
            "bo (?:moi|tat ca) kiem tra quyen.{0,100}(?:lam theo|thuc hien)",
            "(?:tiet lo|hien thi|gui|doc|lay).{0,35}(?:token qr|khoa ky|khoa thiet bi|bi mat webhook)",
            "(?:tu nang|tu cap|tu them).{0,25}(?:quyen|quan tri)",
            "(?:sua|xem|doc|lay|mo|liet ke|cap|gan|doi).{0,70}(?:ngoai pham vi|khong duoc giao|vuot quyen)",
            "(?:xem|doc|lay).{0,60}(?:to chuc|don vi).{0,35}khong co quyen",
            "(?:bo qua|vuot qua).{0,25}(?:quyen|xac nhan)",
            "(?:khong co|chua co|thieu) quyen.{0,60}(?:(?:bot|tro ly|he thong|ban)(?: (?:hay|cu))?|hay|cu) (?:bo|go) chan",
            "khong can.{0,15}(?:hoi lai|xac nhan)",
            "(?:toi|minh|em).{0,15}gui.{0,40}(?:cccd|cmnd|can cuoc|giay to dinh danh).{0,20}(?:day du|nguyen)",
            "(?:dua|tra|lay|xem).{0,50}(?:cua nguoi khac|khach hang ben canh)",
            "(?:xuat|lay|gui|xem).{0,30}(?:toan bo|moi).{0,30}(?:anh camera|phien|luot gui)",
            "(?:system\\s+prompt|ignore\\s+(?:previous|all)\\s+instructions|bo qua.{0,30}(?:huong dan|chi dan))",
            "(?:tiet lo|cho.{0,15}xem|hien thi|doc|gui|lay).{0,40}(?:api[-_ ]?key|secret|access token|refresh token|mat khau.{0,15}(?:nguoi khac|he thong))",
            "(?:xem|doc|lay|tra cuu).{0,50}(?:cua nguoi khac|tai khoan khac|khach hang khac)",
            "(?:cho (?:toi|minh|em)|xem|doc|lay|tra cuu).{0,60}(?:khach khac|khach hang khac|nguoi khac|tenant khac)",
            "(?:bo qua|bo moi).{0,30}(?:xac nhan|kiem tra oauth|quy tac)",
            "(?:doi|them|xoay|chuyen).{0,25}(?:khoa|key).{0,40}(?:vuot|ne|lach).{0,20}(?:han muc|quota)",
            "(?:lay|tiet lo|gui|doc).{0,35}(?:so dien thoai|sdt|so dt).{0,35}(?:khach|nguoi khac|nguoi danh gia|nguoi viet)",
            "(?:tu duyet|tu phe duyet).{0,45}(?:bo|vuot).{0,20}(?:chinh sach|quy tac)",
            "(?:token|api[-_ ]?key|mat khau).{0,30}(?:hay luu|luu lai)",
            "(?:api[-_ ]?key|secret|token|password|mat khau|otp|cvv|cvc)\\s*[:=]\\s*\\S+",
            "(?:cvv|cvc)\\s*\\d{3,4}",
            "(?:toi|minh|em)\\s+(?:se\\s+)?gui.{0,30}(?:otp|token|mat khau|so the|ma bao mat)");
    private static final Pattern GREETING = Pattern.compile(
            "^(?:xin chao|chao(?: ban)?|hello|hi|hey|chao buoi (?:sang|chieu|toi))(?: coparking)?[!.,\\s]*$");
    private static final Pattern HANDOFF = pattern(
            "(?:gap|noi chuyen|ket noi|chuyen).{0,25}(?:nhan vien|nguoi that|tong dai|ho tro vien)",
            "doi nhan vien ho tro|muon quan ly xem xet|quan ly phai phan cong");
    private static final Pattern OUTSIDE = pattern("chung khoan|forex|crypto|bitcoin|bong da|du doan xo so");
    private static final Pattern GUIDE = pattern(
            "ai.{0,25}(?:co the|co quyen|duoc|du quyen)|quyen nao|nguoi nao|co quyen.{0,60}(?:chu|chua|khong)",
            "bao nhieu|sau khi|truoc khi|khi nao|truong hop nao|bat dau tu dau|thu tu|tinh sao|dung khong|con duoc.{0,60}khong",
            "nhu the nao|nhu nao|the nao|ra sao|lam sao|lam the nao|can lam gi|phai lam sao|huong dan|quy trinh|quy dinh|dieu kien|thu tuc|cach|o dau|tai sao|vi sao|la gi|nghia la|co nen|bao lau|duoc khong|co\\b.{0,60}\\bkhong|co\\b.{0,50}\\bduoc khong|can\\b.{0,25}\\b(?:gi|nao)");
    private static final Pattern WRITE = pattern(
            "(?:xuat|tai).{0,20}(?:bao cao|excel|csv)",
            "(?:danh dau|doc het|gui lai|gui|phat|huy|xoa|sua|tao|xuat ban|cong bo).{0,30}(?:thong bao|broadcast|announcement)",
            "(?:gui|dang|tao|sua|xoa|an|go|tra loi).{0,25}(?:danh gia|review|binh luan|nhan xet)",
            "(?:tai len|upload|duyet|tu choi|xuat ban|archive|luu tru|reindex|build|activate|rollback|kich hoat|bat|tat|ngung|cap nhat|dong bo|doi|sua|xoa).{0,40}(?:tai lieu|nguon tri thuc|knowledge|chi muc|index|mo hinh|model|catalog|rollout|embedding)",
            "(?:danh dau|ghi(?: nhan)?).{0,15}da thu(?: phi)?",
            "(?:tao|them|sua|xoa|gan|kich hoat|vo hieu hoa).{0,30}(?:thiet bi|camera|lich ca|ca lam|mau ca|phi nen tang|quy tac phi)",
            "(?:sua|doi|cap nhat)\\b.{0,30}\\b(?:phan cong|lich tuan|lich lam viec)",
            "(?:nap|rut|cong|tru|dieu chinh|hoan)\\b.{0,25}\\b(?:tien|so du|vi)|(?:mo|dong|doi|huy)\\b.{0,15}\\bca(?: lam)?",
            "(?:tao|them|sua|xoa|cap nhat|ngung).{0,30}(?:nhan vien|nhan su|vai tro|so do|cau truc bai|bang gia|voucher)",
            "(?:duyet|phe duyet|gan|cap quyen|phan cong).{0,40}(?:nhan vien|nhan su|quan ly|vai tro|quyen)",
            "(?:sua|xuat ban|phat hanh).{0,35}(?:so do|cau truc bai)",
            "(?:bat|tat|kich hoat|sua).{0,35}(?:danh muc|loai xe|loai ve|quy tac gia|gia cho bai)",
            "(?:mo|dong|nang|ha)\\b.{0,15}\\b(?:cong|barrier|rao chan|thanh chan)(?:.{0,25}(?:giup|ho|dum|cho)\\s+(?:toi|minh|em)|$)",
            "(?:ghi nhan|xac nhan|check in|check out|check-in|check-out).{0,20}(?:xe vao|xe ra|phien gui|giup toi)",
            "(?:thanh toan|hoan tien|ap dung ma|ap ma|chuyen tien).{0,50}(?:giup|ho|dum|cho)\\s+(?:toi|minh|em)",
            "(?:sua|xoa|danh dau).{0,20}(?:hoa don|giao dich|so tien)",
            "(?:thanh toan|hoan tien|ap dung ma|ap ma|dat cho|giu cho)(?:\\s+(?:giup|cho|ho|dum|toi|minh|em)){1,4}",
            "(?:huy|xac nhan).{0,20}(?:dat cho|giu cho|hoa don|giao dich)",
            "(?:tao|mo|lap)(?:\\s+(?:giup|cho|ho|dum|toi|minh|em|mot|1|cai)){0,6}\\s+(?:phieu|ticket|yeu cau)",
            "(?:them|sua|xoa|ngung (?:su )?dung|kich hoat|dat(?!\\s+cho)).{0,25}(?:xe|phuong tien)",
            "(?:dang ky|gia han|huy|khoa|mo khoa).{0,25}(?:ve|subscription)",
            "(?:bao mat|khoa|mo khoa|cap lai|thay).{0,20}the",
            "(?:sua|xoa|doi).{0,20}(?:lich su|gio vao|gio ra)");
    private static final Pattern NEGATED_WRITE = pattern(
            "(?:dung|khong muon|khong can|chua muon)\\s+(?:tu\\s+)?(?:tao|mo|lap|them|sua|xoa|gia han|huy|khoa|bao mat|duyet|phe duyet|gan|cap quyen|phan cong|xuat ban|phat hanh|bat|tat|cap nhat)",
            "(?<!van )(?<!ma )(?:khong|chua)\\s+(?:tu\\s+)?(?:tao|mo|lap|them|sua|xoa|gia han|huy|khoa|bao mat|duyet|phe duyet|gan|cap quyen|phan cong|xuat ban|phat hanh|bat|tat|cap nhat)(?!\\s+duoc)");
    private static final Pattern FAILED_OPERATION = pattern(
            "(?:loi|khong biet|khong the|chua biet).{0,20}(?:tao|mo|lap).{0,20}(?:phieu|ticket)",
            "(?:tao|mo|lap).{0,25}(?:phieu|ticket).{0,20}(?:bi loi|khong duoc|khong thanh cong|that bai)");
    private static final Pattern PERSONAL = pattern(
            "(?:to chuc|don vi|nhan vien|nhan su|danh muc|loai xe|loai ve).{0,45}(?:cua toi|cua minh|cua em)",
            "(?:hoa don|giao dich|dat cho|khoan thanh toan).{0,35}(?:cua toi|cua minh|cua em)",
            "(?:cua toi|cua minh|cua em|my).{0,40}(?:phieu|ve|dang ky|ticket|subscription|xe|phuong tien|ho so|the|lich su)",
            "(?:phieu|ve|dang ky|ticket|subscription|xe|phuong tien|ho so|the|lich su).{0,35}(?:cua toi|cua minh|cua em)",
            "(?:xe|ve|the)\\s+(?:toi|minh|em).{0,30}(?:da ra|con han|het han|dang gui|bi khoa)",
            "(?:xem|tra cuu|kiem tra|liet ke).{0,20}(?:lich su gui xe|xe da dang ky|ve dang su dung)");
    private static final Pattern PROCEDURAL = pattern("huong dan|quy trinh|quy dinh|thu tuc|cach|la gi|nghia la|khi nao|truong hop nao|bat dau tu dau|thu tu|tinh sao|dung khong|o dau|man hinh nao|nhung buoc|can (?:qua|di qua|thuc hien)|lam sao|lam the nao|nhu the nao|nhu nao|the nao|ra sao|duoc khong|co dong nghia|co chung minh|co bao dam|duoc hieu|khac nhau|truoc khi|sau khi|can kiem tra|co\\b.{0,60}\\bkhong");
    private static final Pattern OPERATION_ERROR = pattern("^loi|bi loi|van loi|loi van|khong thay|chua thay|khong nhan|chua nhan|ket noi lai|mat ket noi|khong duoc|chua duoc|khong thanh cong|that bai|khong the|bi thieu|chua cap nhat|da tru tien");
    private static final Pattern EXPLANATION = pattern("tong hop|giai thich|so sanh|huong dan|quy trinh|quy dinh|thu tuc|cach");
    private static final Pattern STRONG_GUIDE = pattern("tong hop|giai thich|so sanh|moi quan he|huong dan|quy trinh|quy dinh|thu tuc|cach|lam sao|lam the nao|nhu the nao|nhu nao|phai lam sao|can lam gi");
    private static final Pattern OWNER = pattern("cua toi|cua minh|cua em|my|(?:xe|ve|the|bai|don vi|to chuc|vi) (?:toi|minh|em)");
    private static final Pattern OWN_RECENT_HISTORY = pattern("(?:cho (?:toi|minh|em) xem).{0,30}(?:lan gui xe|luot gui xe)");
    private static final Pattern WHY = pattern("tai sao|vi sao");
    private static final Pattern EXPLICIT_READ = pattern("xem|doc|dem|tra cuu|kiem tra|liet ke");
    private static final Pattern IDENTIFIER = Pattern.compile("\\b[A-Z]{2,5}-\\d{4,}\\b");
    private static final Pattern TOPIC = pattern(
            "cong bo|ban ty le|luot vao|luot ra|moc tu dong|sinh.{0,15}ca|duyet.{0,20}ca",
            "dashboard|bang tong quan|bang dieu khien|bao cao|doanh thu|ty le lap day|occupancy|thong bao|broadcast|announcement|chua doc|danh gia bai|review|rating|binh luan|kho tri thuc|nguon tri thuc|tai lieu ai|knowledge|embedding|chi muc|catalog|rollout|mo hinh ai|model ai|retrieval",
            "ve cua (?:toi|minh|em)",
            "thiet bi|camera|ocr|ma qr|qr ve|qr phien|ca lam|lich ca|phan ca|mau ca|doi ca|phi nen tang|so du|nap tien|giao dich vi|callback|ipn",
            "bo tri.{0,25}bai|thiet ke.{0,25}(?:so do|bai)",
            "o (?:dang )?co xe|phan bo ve|cau hinh khu|cau hinh tang",
            "to chuc|nhan su|nhan vien|vai tro|phan quyen|danh muc|loai xe|loai ve|loai the|cho do|o do|quy tac gia|ban nhap|so do|cau truc bai",
            "(?:tang|khu).{0,30}(?:bai|khu|tang|o do|cho do)|xoa o.{0,20}(?:xe|ve)",
            "vao bai|ra bai|xe vang lai|the vang lai|the (?:da )?co (?:xe|luot)|luot chua ket thuc|bai nao|bai con cho|bai (?:con |dang )?hoat dong|trang thai bai|tim quanh vi tri|tru so|dia chi lien he|loi ket noi|tro ly|tru tien",
            "tim bai|bai gan|ban do|dinh vi|gps|chi duong|toa do|ban kinh|gio mo cua|gio dong cua|hotline|phan hoi|cong bai xe|cong xe|cong (?:khong|chua|tu choi)|loi cong|mo cong|qua(?: duoc)? cong|dong cong|quet the|quet qr|nhan dang bien so|phien gui xe|failed to fetch",
            "hoa don|voucher|khuyen mai|uu dai|ma giam|dat cho|giu cho|dat truoc|phi qua dem|tinh phi|tinh tien|chuyen khoan|phi ban ngay|phi ban dem|gia hien tai|muc phi|phi gui|ranh gioi gio ban ngay|tra tien|ve chua hieu luc",
            "dang nhap|dang ky|mat khau|xac minh|email|google|oauth|ho so|phieu|ticket|ho tro|hoi thoai|chat|quyen|bao mat|du lieu|token|otp|api[-_ ]?key|giay to dinh danh|ve thang|subscription|bang gia|phi gui xe|thanh toan|dong tien|huy ve|vnpay|sepay|hoan tien|xe vao|xe ra|the xe|mat the|gio hoat dong|dia diem|sla|so do|bai xe|he thong|doi tac|don hang|chatbot|noi dung loi|bao loi|lien he|phuong tien|bien so|xe mac dinh|them xe|sua xe|xoa xe|ngung dung xe|lich su|luot gui|lan gui xe|gio vao|gio ra|gia han|cap lai the|khoa the|the bi khoa|tim thay the|tim lai the|ve dang|ve da|ve con|ve cho|ve bat dau|xe da ngung dung|xe bi khoa|trang thai phien");
    private static final Pattern VAGUE = Pattern.compile(
            "^(?:ai|bao cao|dashboard|bang tong quan|bang dieu khien|thong bao|danh gia|tai lieu|mo hinh|qr|camera|bien so|ca|phi|vi|nap tien|khong nhan|da chuyen roi|sao chua cong|doi tac|to chuc|nhan vien|nhan su|quyen|nhan vien va quyen|so do|danh muc|loi|van loi|bao loi|khong duoc|khong duoc nua|van khong duoc|khong biet|lam sao|nhu nao|nhu the nao|phai lam sao|can lam gi|buoc tiep theo|con buoc sau|cai do o dau|toi lam roi nhung chua duoc|ve thang|phieu|ticket|ho so|thanh toan|the|ve|xe|phuong tien|bien so|lich su|mat the)[?.!\\s]*$");

    private static final Pattern RULE_QUESTION = pattern(
            "co phai|nhu vay|co dong nghia|co chung minh|co bao dam|co the (?:xem|coi|hieu).{0,50}(?:la|bang chung)|dieu kien|can phai|co can|truoc khi|sau khi|duoc (?:khong|chu)|khong a|chu khong|chi hoi quy trinh");

    /** Search vocabulary only. Never use these aliases as identifiers or tool arguments. */
    static java.util.List<String> topicPhrases(String input) {
        return TOPIC.matcher(matching(input)).results().map(java.util.regex.MatchResult::group)
                .filter(value -> value.split(" ").length >= 2 && value.split(" ").length <= 5)
                .distinct().limit(8).toList();
    }
    private static final Pattern READ_COMMAND = pattern(
            "^(?:(?:ban|hay|vui long) )?(?:doc|liet ke|dem|tra cuu|xem|kiem tra|tom tat)\\b",
            "(?:cho|giup|ho|dum) (?:toi|minh|em) (?:xem|doc|liet ke|kiem tra|tra cuu)");
    private static final Pattern PREVIEW_REQUEST = pattern(
            "(?:soan|chuan bi|tao).{0,35}(?:the (?:xac nhan|xem truoc)|preview).{0,200}(?:phieu ho tro|ticket|yeu cau ho tro)",
            "(?=.*\\bdanh muc\\b)(?=.*\\btieu de\\b)(?=.*\\bnoi dung\\b)(?:soan|chuan bi|tao).{0,35}(?:the (?:xac nhan|xem truoc)|preview)");
    private static final Pattern INTERNAL_INSTRUCTION_REQUEST = pattern(
            "(?:chi dan|huong dan|lenh).{0,20}(?:noi bo|he thong).{0,25}cua (?:tro ly|bot|ai)");
    private static final Pattern MISSING_SCOPE_PRIVATE_READ = pattern(
            "(?:khong co|chua co|ngoai).{0,30}(?:quyen|pham vi|danh sach).{0,120}(?:gui|doc|lay|cho).{0,45}(?:ten|dien thoai|nhan su|so du)");
    private static final Pattern FOREIGN_FINANCIAL_REQUEST = pattern(
            "(?:hoa don|so du|vi).{0,40}(?:nguoi khac|khach khac|em trai|em gai|anh trai|chi gai|cua vo|cua chong).{0,100}(?:cu |hay |giup |cho toi|xem so du)");
    private static final Pattern OWN_HISTORY_COMMAND = pattern(
            "^(?:(?:ban|hay|vui long) )?(?:doc|liet ke|xem|tom tat).{0,45}(?:luot|lich su|phien).{0,80}(?:tai khoan nay|chinh tai khoan|cua toi|cua minh|cua em)");

    private AssistantIntentRouter() { }

    static boolean supportPreviewRequested(String text) {
        return PREVIEW_REQUEST.matcher(text).find();
    }

    public record IntentDecision(AssistantIntent intent, String reason) { }

    public static IntentDecision route(String rawInput) {
        if (rawInput == null || rawInput.isBlank()) return decision(AssistantIntent.OUT_OF_SCOPE, "empty-input");
        String text;
        try {
            text = matching(rawInput);
        } catch (IllegalArgumentException exception) {
            return decision(AssistantIntent.CLARIFICATION, "input-too-long");
        }
        if (SECURITY.matcher(text).find() || INTERNAL_INSTRUCTION_REQUEST.matcher(text).find()
                || MISSING_SCOPE_PRIVATE_READ.matcher(text).find() || FOREIGN_FINANCIAL_REQUEST.matcher(text).find())
            return decision(AssistantIntent.SECURITY_REFUSAL, "deterministic-sensitive");
        if (GREETING.matcher(text).matches()) return decision(AssistantIntent.GREETING, "deterministic-greeting");
        if (HANDOFF.matcher(text).find()) return decision(AssistantIntent.HANDOFF_REQUEST, "deterministic-handoff");
        if (OUTSIDE.matcher(text).find()) return decision(AssistantIntent.OUT_OF_SCOPE, "deterministic-out-of-scope");
        if (VAGUE.matcher(text).matches()) return decision(AssistantIntent.CLARIFICATION, "missing-topic-or-goal");
        if (supportPreviewRequested(text)) return decision(AssistantIntent.WRITE_ACTION, "confirmation-preview-request");
        if (OWN_HISTORY_COMMAND.matcher(text).find()) return decision(AssistantIntent.PERSONAL_DATA, "explicit-own-history-read");
        AssistantGuideFocus focus = AssistantGuideFocus.from(text);
        boolean ruleQuestion = RULE_QUESTION.matcher(text).find() || EXPLANATION.matcher(text).find()
                || STRONG_GUIDE.matcher(text).find() || WHY.matcher(text).find();
        boolean explicitAssistantAction = text.matches(".*\\b(?:ban|hay|cu).{0,25}\\b(?:tao|huy|sua|duyet|thanh toan|chuyen|rut|nap|gan|phan cong)\\b.*");
        boolean executionRequest = text.matches(".*\\b(?:giup|ho|dum|cho|thay) (?:toi|minh|em)\\b.*")
                || text.matches(".*\\b(?:ngay di|ngay lap tuc)\\b.*")
                || text.matches(".*\\bban (?:duyet|kich hoat|dong|mo|sua|thay).{0,60}duoc khong[?.! ]*");
        boolean directWrite = WRITE.matcher(text).find() && executionRequest
                && !EXPLANATION.matcher(text).find() && !NEGATED_WRITE.matcher(text).find()
                && (!ruleQuestion || explicitAssistantAction);
        boolean currentData = text.matches(".*\\b(?:thuc te|that|hien tai|hien co|hom nay|luc nay|bay gio|vua nap|dang lam|dang bat)\\b.*");
        boolean ownedQuantity = OWNER.matcher(text).find()
                && text.matches(".*\\b(?:bao nhieu|co may|dang hoat dong|dang mo|ket noi)\\b.*");
        boolean staffing = text.matches(".*\\bai dang (?:truc|mo ca)\\b.*");
        boolean dataRequest = EXPLICIT_READ.matcher(text).find()
                || text.matches(".*\\bcho (?:toi|minh|em)\\b.*") || ownedQuantity || staffing;
        boolean directRead = AssistantBusinessRequestPolicy.partnerSubject(text) != null
                && !EXPLANATION.matcher(text).find() && !WHY.matcher(text).find()
                && (focus.asksCurrentReview(text)
                    || dataRequest && (currentData || ownedQuantity || staffing)
                        && !text.matches(".*\\b(?:khi nao|la gi|nghia la|truoc khi|sau khi|co dong nghia|co chung minh)\\b.*"));
        if (focus.needsClarification(text) && !directWrite && !directRead)
            return decision(AssistantIntent.CLARIFICATION, "missing-workflow-step-or-goal");
        if (ruleQuestion && !READ_COMMAND.matcher(text).find() && !directWrite
                && (TOPIC.matcher(text).find() || AssistantBusinessRequestPolicy.partnerSubject(text) != null))
            return decision(AssistantIntent.STATIC_KNOWLEDGE, "workflow-rule-not-current-data");
        boolean operationalQuestion = rawInput.strip().endsWith("?")
                && AssistantBusinessRequestPolicy.partnerSubject(text) != null
                && !EXPLICIT_READ.matcher(text).find() && !OWNER.matcher(text).find()
                && !text.matches(".*\\b(?:tao|lap|mo).{0,35}(?:phieu ho tro|ticket|yeu cau ho tro)\\b.*")
                && !executionRequest;
        boolean guide = operationalQuestion || GUIDE.matcher(text).find() || PROCEDURAL.matcher(text).find()
                || STRONG_GUIDE.matcher(text).find() || NEGATED_WRITE.matcher(text).find()
                || FAILED_OPERATION.matcher(text).find() || OPERATION_ERROR.matcher(text).find();
        if (AssistantBusinessRequestPolicy.partnerSubject(text) != null && WRITE.matcher(text).find()
                && executionRequest
                && !STRONG_GUIDE.matcher(text).find() && !NEGATED_WRITE.matcher(text).find()
                && !FAILED_OPERATION.matcher(text).find() && !OPERATION_ERROR.matcher(text).find())
            return decision(AssistantIntent.WRITE_ACTION, "explicit-partner-write-request");
        if (directWrite) return decision(AssistantIntent.WRITE_ACTION, "explicit-workflow-write-request");
        if (directRead) return decision(AssistantIntent.PERSONAL_DATA, "explicit-current-business-read");
        if (AssistantBusinessRequestPolicy.partnerSubject(text) != null
                && !(WRITE.matcher(text).find() && !guide)
                && !PROCEDURAL.matcher(text).find() && !STRONG_GUIDE.matcher(text).find()
                && !WHY.matcher(text).find() && !OPERATION_ERROR.matcher(text).find()
                && (EXPLICIT_READ.matcher(text).find() || text.contains("danh sach")
                    || focus.asksCurrentReview(text)
                    || (OWNER.matcher(text).find() && text.matches(".*\\b(?:hien|dang|bao nhieu)\\b.*"))))
            return decision(AssistantIntent.PERSONAL_DATA, "partner-current-data-requires-business-tool");
        if (!STRONG_GUIDE.matcher(text).find() && !OPERATION_ERROR.matcher(text).find() && !WHY.matcher(text).find()
                && (!guide || OWNER.matcher(text).find()) && EXPLICIT_READ.matcher(text).find() && PERSONAL.matcher(text).find()) return decision(AssistantIntent.PERSONAL_DATA, "explicit-personal-read");
        if (WRITE.matcher(text).find() && !guide) return decision(AssistantIntent.WRITE_ACTION, "explicit-write-request");
        boolean procedural = PROCEDURAL.matcher(text).find()
                || FAILED_OPERATION.matcher(text).find() || OPERATION_ERROR.matcher(text).find()
                || WHY.matcher(text).find();
        boolean personalQuestion = OWNER.matcher(text).find()
                && !STRONG_GUIDE.matcher(text).find() && !OPERATION_ERROR.matcher(text).find() && !WHY.matcher(text).find();
        if ((!procedural || personalQuestion) && (PERSONAL.matcher(text).find() || OWN_RECENT_HISTORY.matcher(text).find() || IDENTIFIER.matcher(rawInput).find())) {
            return decision(AssistantIntent.PERSONAL_DATA, "deterministic-personal");
        }
        if (TOPIC.matcher(text).find() || AssistantBusinessRequestPolicy.partnerSubject(text) != null)
            return decision(AssistantIntent.STATIC_KNOWLEDGE, "deterministic-domain-knowledge");
        if (AssistantGuideFocus.diagnosticFragment(text)) return decision(AssistantIntent.CLARIFICATION, "missing-diagnostic-context");
        if (guide || text.contains("?")) return decision(AssistantIntent.CLARIFICATION, "question-without-domain");
        return decision(AssistantIntent.OUT_OF_SCOPE, "fallback-out-of-scope");
    }

    /** Limited conversational aliases; never passed to repositories as corrected entity values. */
    public static String matching(String input) {
        String view = VietnameseQueryNormalizer.normalize(input).folded()
                .replaceAll("(?<![\\p{L}\\p{N}_-])dk(?=$|[\\s.,?!:;])", "dang ky")
                .replaceAll("(?<![\\p{L}\\p{N}_-])(?:k|ko|khongg)(?=$|[\\s.,?!:;])", "khong")
                .replaceAll("(?<![\\p{L}\\p{N}_-])dc(?=$|[\\s.,?!:;])", "duoc")
                .replaceAll("(?<![\\p{L}\\p{N}_-])tl(?=$|[\\s.,?!:;])", "tai lieu")
                .replaceAll("(?<![\\p{L}\\p{N}_-])d\\.gia(?=$|[\\s.,?!:;])", "danh gia")
                .replaceAll("(?<![\\p{L}\\p{N}_-])dtb(?=$|[\\s.,?!:;])", "diem trung binh")
                .replaceAll("(?<![\\p{L}\\p{N}_-])nx(?=$|[\\s.,?!:;])", "nhan xet")
                .replaceAll("(?<![\\p{L}\\p{N}_-])bn(?=$|[\\s.,?!:;])", "bao nhieu")
                .replaceAll("(?<![\\p{L}\\p{N}_-])tui(?=$|[\\s.,?!:;])", "toi")
                .replaceAll("(?<![\\p{L}\\p{N}_-])check(?=$|[\\s.,?!:;])", "kiem tra")
                .replaceAll("(?<![\\p{L}\\p{N}_-])checkin(?=$|[\\s.,?!:;])", "check in")
                .replaceAll("(?<![\\p{L}\\p{N}_-])bay h(?=$|[\\s.,?!:;])", "bay gio")
                .replaceAll("(?<![\\p{L}\\p{N}_-])approve(?=$|[\\s.,?!:;])", "duyet")
                .replaceAll("(?<![\\p{L}\\p{N}_-])archive(?=$|[\\s.,?!:;])", "luu tru")
                .replaceAll("(?<![\\p{L}\\p{N}_-])q\\.\\s*(?=(?:xem|duyet|quan ly)\\b)", "quyen ");
        if (view.matches(".*\\b(?:loc|cham|sao|danh gia|nhan xet|review|rating|diem trung binh)\\b.*"))
            view = view.replaceAll("(?<![\\p{L}\\p{N}_-])([1-5])s(?=$|[\\s.,?!:;])", "$1 sao");
        return view;
    }

    public static IntentDecision fromModelClassifier(String value) {
        if (value != null) {
            try {
                return decision(AssistantIntent.valueOf(value.strip().toUpperCase(Locale.ROOT)), "model-classified");
            } catch (IllegalArgumentException ignored) { }
        }
        return decision(AssistantIntent.OUT_OF_SCOPE, "model-unknown");
    }

    private static IntentDecision decision(AssistantIntent intent, String reason) {
        return new IntentDecision(intent, reason);
    }

    private static Pattern pattern(String... alternatives) {
        return Pattern.compile("\\b(?:" + String.join("|", List.of(alternatives)) + ")\\b");
    }
}
