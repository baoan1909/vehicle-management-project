-- Update only the original seeded copy; preserve guide steps edited by administrators.
UPDATE notification.user_guide_steps AS step
SET title = 'Tự động tìm bãi gần bạn',
    body = 'Khi mở trang, trình duyệt xin quyền vị trí. Nếu bạn cho phép, bản đồ và các bãi trong bán kính đã chọn sẽ tự hiển thị. Bạn cũng có thể chọn địa chỉ hoặc một điểm trên bản đồ.'
FROM notification.user_guide_versions AS version
JOIN notification.user_guides AS guide ON guide.guide_id = version.guide_id
WHERE step.guide_version_id = version.guide_version_id
  AND guide.code = 'CUSTOMER_NEARBY_PARKING_DISCOVERY'
  AND step.anchor_key = 'CUSTOMER.NEARBY.LOCATION_MODE'
  AND step.body = 'Bạn quyết định dùng GPS, chọn trên bản đồ hoặc nhập địa chỉ; hệ thống không tự xin vị trí từ hướng dẫn.';

UPDATE notification.user_guide_steps AS step
SET title = 'Cập nhật bán kính',
    body = 'Sau khi trang tự tìm bãi, thay đổi bán kính rồi nhấn Áp dụng để cập nhật danh sách kết quả.'
FROM notification.user_guide_versions AS version
JOIN notification.user_guides AS guide ON guide.guide_id = version.guide_id
WHERE step.guide_version_id = version.guide_version_id
  AND guide.code = 'CUSTOMER_NEARBY_PARKING_DISCOVERY'
  AND step.anchor_key = 'CUSTOMER.NEARBY.SEARCH_ACTION'
  AND step.body = 'Chủ động nhấn Áp dụng sau khi chọn vị trí và bán kính.';
