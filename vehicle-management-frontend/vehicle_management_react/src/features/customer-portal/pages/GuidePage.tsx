import { useState } from "react";
import { Link } from "react-router-dom";

import { Card } from "@/components/ui";
import { HelpSectionHeading, PublicHelpPage, publicHelpActionClassName } from "@/features/customer-portal/components/PublicHelpPage";
import { UnderlineTabs } from "@/shared/components/ui/UnderlineTabs";

const guideSteps = [
  ["Vào cổng", "Đưa xe vào làn gửi xe và chờ hệ thống ghi nhận.", "fas fa-sign-in-alt"],
  ["Nhận diện xe", "Camera nhận diện biển số hoặc nhân viên quẹt thẻ.", "fas fa-camera"],
  ["Theo dõi thời gian", "Thời gian gửi xe được tính tự động theo khung giờ.", "far fa-clock"],
  ["Thanh toán", "Thanh toán phí khi ra bãi và hoàn tất phiên gửi xe.", "fas fa-receipt"],
];

const frequentlyAskedQuestions = [
  {
    answer: "Có. Bạn có thể thêm nhiều phương tiện vào hồ sơ, nhưng từng xe cần được phê duyệt trước khi đăng ký và sử dụng vé gửi xe.",
    question: "Tôi có thể đăng ký nhiều xe không?",
  },
  {
    answer: "Hãy báo ngay cho nhân viên bãi xe và cung cấp thông tin xác minh. Thẻ cũ sẽ bị khóa; khách đăng ký được cấp thẻ thay thế sau khi hoàn tất phí và quy trình báo mất.",
    question: "Mất thẻ xe thì làm gì?",
  },
  {
    answer: "Sau khi đăng nhập, chọn mục Lịch sử gửi xe trong cổng khách hàng để xem thời gian vào, thời gian ra, chi phí và hình ảnh của từng phiên.",
    question: "Xem lịch sử gửi xe ở đâu?",
  },
];

type GuideTab = "VISITOR" | "CUSTOMER" | "FAQ";

export function GuidePage() {
  const [activeTab, setActiveTab] = useState<GuideTab>("VISITOR");
  const [openQuestion, setOpenQuestion] = useState<number | null>(null);

  return (
    <PublicHelpPage title="Hướng dẫn sử dụng CoParking" description="Tìm hiểu quy trình gửi xe, đăng ký dịch vụ và giải đáp các câu hỏi thường gặp." eyebrow="Hướng dẫn & giải đáp" icon="fas fa-book-open">
      <Card className="tw-overflow-hidden">
        <UnderlineTabs<GuideTab> value={activeTab} onChange={setActiveTab} ariaLabel="Nhóm hướng dẫn" idPrefix="public-guide"
          tabs={[{ label: "Khách vãng lai", value: "VISITOR" }, { label: "Khách đăng ký", value: "CUSTOMER" }, { label: "Câu hỏi thường gặp", value: "FAQ" }]}
          className="!tw-h-auto !tw-items-stretch !tw-gap-0 [&_button]:tw-h-auto [&_button]:tw-min-h-[56px] [&_button]:tw-min-w-0 [&_button]:tw-flex-1 [&_button]:tw-justify-center [&_button]:tw-whitespace-normal [&_button]:tw-px-2 [&_button]:tw-py-3 [&_button]:tw-text-center [&_button]:tw-text-[0.9rem] sm:[&_button]:tw-text-[1.0625rem]" />
        <section role="tabpanel" id={`public-guide-${activeTab}-panel`} aria-labelledby={`public-guide-${activeTab}-tab`} tabIndex={0} className="tw-p-5 tw-outline-none sm:tw-p-7">
          {activeTab === "VISITOR" ? <>
            <HelpSectionHeading title="Quy trình gửi xe vãng lai" description="Bốn bước đơn giản cho mỗi lượt gửi xe tại bãi." icon="fas fa-car-side" />
            <ol className="tw-m-0 tw-grid tw-list-none tw-gap-4 tw-p-0 sm:tw-grid-cols-2 lg:tw-grid-cols-4">
              {guideSteps.map(([title, text, icon], index) => (
                <li key={title} className="tw-relative tw-rounded-vm-lg tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-vm-slate-25 tw-p-5">
                  <div className="tw-mb-5 tw-flex tw-items-center tw-justify-between tw-gap-3">
                    <span aria-hidden="true" className="tw-grid tw-h-12 tw-w-12 tw-place-items-center tw-rounded-vm-lg tw-bg-white tw-text-xl tw-text-vm-primary tw-shadow-sm"><i className={icon} /></span>
                    <span className="tw-text-[0.8125rem] tw-font-bold tw-uppercase tw-tracking-wider tw-text-vm-slate-500">Bước 0{index + 1}</span>
                  </div>
                  <h3 className="tw-m-0 tw-text-lg tw-font-bold tw-text-vm-slate-900">{title}</h3>
                  <p className="tw-m-0 tw-mt-2 tw-text-base tw-leading-7 tw-text-vm-slate-500 sm:tw-text-[1.0625rem]">{text}</p>
                </li>
              ))}
            </ol>
          </> : null}

          {activeTab === "CUSTOMER" ? <div className="tw-grid tw-gap-7 lg:tw-grid-cols-2">
            <article>
              <HelpSectionHeading title="Khách đăng ký cần làm gì?" description="Quản lý phương tiện và vé gửi xe trong tài khoản của bạn." icon="fas fa-user-check" />
              <ol className="tw-m-0 tw-grid tw-list-none tw-gap-4 tw-p-0">
                {["Đăng ký tài khoản", "Cập nhật hồ sơ cá nhân", "Thêm xe của tôi", "Chọn vé tháng / quý / năm", "Theo dõi lịch sử gửi xe"].map((item, index) => (
                  <li className="tw-flex tw-items-center tw-gap-3 tw-text-base tw-leading-7 sm:tw-text-[1.0625rem]" key={item}><span className="tw-grid tw-h-7 tw-w-7 tw-flex-none tw-place-items-center tw-rounded-full tw-bg-brand-50 tw-text-sm tw-font-bold tw-text-vm-primary">{index + 1}</span>{item}</li>
                ))}
              </ol>
              <Link className={`${publicHelpActionClassName} tw-mt-6 tw-w-full sm:tw-w-auto`} to="/register">Đăng ký ngay<i className="fas fa-arrow-right" aria-hidden="true" /></Link>
            </article>
            <article className="tw-rounded-vm-lg tw-border tw-border-solid tw-border-brand-100 tw-bg-brand-50/50 tw-p-5">
              <HelpSectionHeading title="Quy định & lưu ý" description="Một vài lưu ý để quá trình gửi xe thuận tiện hơn." icon="fas fa-shield-alt" />
              <ul className="tw-m-0 tw-grid tw-list-none tw-gap-4 tw-p-0">
                {["Giữ thẻ xe trong suốt quá trình gửi", "Mất thẻ cần cung cấp thông tin xác minh", "Vé đăng ký chỉ áp dụng cho xe đã được duyệt", "Qua đêm áp dụng mức phí riêng"].map((item) => (
                  <li className="tw-flex tw-items-start tw-gap-3 tw-text-base tw-leading-7 sm:tw-text-[1.0625rem]" key={item}><i className="far fa-check-circle tw-mt-1 tw-flex-none tw-text-vm-primary" aria-hidden="true" />{item}</li>
                ))}
              </ul>
            </article>
          </div> : null}

          {activeTab === "FAQ" ? <>
            <HelpSectionHeading title="Câu hỏi thường gặp" description="Chọn câu hỏi để xem giải đáp chi tiết." icon="far fa-question-circle" />
            <div className="tw-grid tw-gap-3">
              {frequentlyAskedQuestions.map((item, index) => {
                const isOpen = openQuestion === index;
                return (
                  <article className={`tw-overflow-hidden tw-rounded-vm-md tw-border tw-border-solid ${isOpen ? "tw-border-brand-100 tw-bg-brand-50/50" : "tw-border-vm-slate-100 tw-bg-white"}`} key={item.question}>
                    <button id={`guide-question-${index}`} className="tw-flex tw-min-h-14 tw-w-full tw-items-center tw-justify-between tw-gap-4 tw-border-0 tw-bg-transparent tw-px-4 tw-py-4 tw-text-left tw-text-[1.0625rem] tw-font-semibold tw-text-vm-slate-900 focus-visible:tw-outline-none focus-visible:tw-shadow-vm-focus sm:tw-text-lg" type="button" aria-expanded={isOpen} aria-controls={`guide-answer-${index}`} onClick={() => setOpenQuestion(isOpen ? null : index)}>
                      <span>{item.question}</span><i className={`fas fa-chevron-down tw-flex-none tw-text-xs tw-text-vm-primary tw-transition-transform ${isOpen ? "tw-rotate-180" : ""}`} aria-hidden="true" />
                    </button>
                    <div id={`guide-answer-${index}`} role="region" aria-labelledby={`guide-question-${index}`} hidden={!isOpen} className="tw-px-4 tw-pb-4"><p className="tw-m-0 tw-text-base tw-leading-7 tw-text-vm-slate-500 sm:tw-text-[1.0625rem]">{item.answer}</p></div>
                  </article>
                );
              })}
            </div>
          </> : null}
        </section>
      </Card>

      <Card className="tw-flex tw-flex-col tw-items-start tw-justify-between tw-gap-5 tw-p-5 sm:tw-flex-row sm:tw-items-center sm:tw-p-7">
        <div className="tw-flex tw-items-start tw-gap-4">
          <span aria-hidden="true" className="tw-grid tw-h-12 tw-w-12 tw-flex-none tw-place-items-center tw-rounded-full tw-bg-brand-50 tw-text-xl tw-text-vm-primary"><i className="fas fa-headset" /></span>
          <div><h2 className="tw-m-0 tw-text-[1.375rem] tw-font-bold tw-text-vm-slate-900 sm:tw-text-2xl">Bạn cần hỗ trợ thêm?</h2><p className="tw-m-0 tw-mt-2 tw-text-base tw-leading-7 tw-text-vm-slate-500 sm:tw-text-[1.0625rem]">Liên hệ với CoParking để được hướng dẫn hoặc gửi yêu cầu hỗ trợ.</p></div>
        </div>
        <Link className={`${publicHelpActionClassName} tw-w-full tw-flex-none sm:tw-w-auto`} to="/contact">Liên hệ hỗ trợ<i className="fas fa-arrow-right" aria-hidden="true" /></Link>
      </Card>
    </PublicHelpPage>
  );
}
