# Minh chứng kiểm thử CoParking ngày 20/12/2026

Các tệp trong thư mục này là bản lưu của lượt đo và kiểm thử ngày 20/12/2026. Maven sinh lại thư mục \`target/\` khi build. Các đường dẫn ở cột cuối tính từ thư mục gốc của repo ứng dụng.

| Minh chứng | Đường dẫn cục bộ khi chạy | Đường dẫn lưu trong repo |
|---|---|---|
| Độ phủ JaCoCo | \`vehicle-management-backend/vehicle-management/target/site/jacoco-core-verified/\` | \`docs/testing-evidence/20261220/jacoco/\` |
| Kết quả NFR-01 | \`vehicle-management-backend/vehicle-management/target/qa-evidence/NFR01-Retest6-20261220/nfr01-results.json\` | \`docs/testing-evidence/20261220/nfr01-results.json\` |
| Rà defect trước sửa | \`vehicle-management-backend/vehicle-management/target/qa-evidence/NFR01-Retest6-20261220/qa-review.json\` | \`docs/testing-evidence/20261220/qa-review-before-fix.json\` |
| Hồi quy Maven sau sửa nghiệp vụ gia hạn và giữ chỗ CASH | \`vehicle-management-backend/vehicle-management/target/renewal-cash-regression.log\` | \`docs/testing-evidence/20261220/renewal-cash-regression-summary.txt\` |

## Độ phủ dòng lệnh của nhóm cốt lõi

| Nhóm | Số dòng được thực thi / tổng số dòng đo | Độ phủ |
|---|---:|---:|
| Vào/ra xe | 1.021 / 1.358 | 75,18% |
| Tính phí | 139 / 144 | 96,53% |
| Phân quyền | 190 / 238 | 79,83% |

Mỗi nhóm có \`jacoco.xml\` và \`jacoco.csv\`. XML giữ số đếm JaCoCo và đã bỏ mã nhận dạng phiên đo. CSV được sao chép nguyên bản.

## Kết quả NFR-01

Lượt đo sử dụng 1.000 lượt gửi xe làm dữ liệu và 5 người dùng ảo. Mỗi nhóm API có 100/100 phản hồi hợp lệ trong ngưỡng 3 giây. p95 lần lượt là 1.078 ms cho danh sách phiên gửi xe, 1.078 ms cho danh sách hóa đơn và 656 ms cho danh sách bãi xe. Tệp JSON lưu 300 phép đo.

## Rà lỗi và hồi quy

Bản rà trước sửa ghi một nguyên nhân Critical liên quan đến \`BUG_UC16_API_011\` và \`BUG_UC16_API_013\`, cùng một lỗi Major \`BUG_UC17_API_013\`. Kết quả rà áp dụng cho nhóm sáu hồ sơ. Báo cáo Katalon sau sửa ghi 7/7 ca và 44/44 bước đạt. Lượt hồi quy Maven ghi 86 ca, 0 thất bại, 0 lỗi và 0 bỏ qua.

Kết quả Katalon nằm trong repo [vehicle-test-automation](https://github.com/baoan1909/vehicle-test-automation), tại:

\`Reports/20261220_143831/TheoKeHoach/Smoke/TS_KHKT_Retest_SauSuaLoi_20261220/20261220_143831/TemplateReport/execution-results.json\`
