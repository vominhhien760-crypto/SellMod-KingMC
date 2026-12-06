# SellMod – KingMC (Fabric 1.21.11)

Bản tùy chỉnh giữ mã nguồn và bộ máy bán hàng SellMod gốc, bổ sung theo dõi số đơn KingMC và thông báo giao dịch.

## Các lệnh

- `/order`: lệnh của KingMC để mở kho đơn hàng. Chọn đơn/vật phẩm trong GUI của server như bình thường.
- `/ah sell <giá>`: lệnh KingMC để đăng vật phẩm đang cầm với giá chỉ định. SellMod kiểm tra hạn mức trước khi gửi lệnh.
- `/ah sell log <tên vật phẩm>`: lệnh tra cứu của KingMC; SellMod để nguyên lệnh này, không tính nó là thao tác đăng bán.
- `/sellmod listings <0-15>`: đồng bộ số đơn đang được rao trên tài khoản trước lần dùng đầu tiên hoặc sau khi cài lại mod.
- `/sellmod status`: xem số đơn đang rao và số yêu cầu đăng bán đang chờ server xác nhận.

## Hạn mức 15 đơn

SellMod cần biết số đơn có sẵn trên tài khoản trước khi chặn lệnh mới. Mở giao diện chợ của KingMC, đếm số đơn của bạn đang còn hiệu lực, sau đó nhập con số đó. Ví dụ, nếu đang có 4 đơn:

`/sellmod listings 4`

Sau đó mod chỉ cho gửi lệnh đăng bán khi tổng số đơn đã xác nhận và số yêu cầu đang chờ nhỏ hơn 15. Khi nhận được thông báo đăng bán theo mẫu trong ảnh KingMC (`Bạn đã bán x64 [Tên vật phẩm] với giá $ 1K`), bộ đếm tăng 1. Khi nhận được thông báo người khác mua đơn (`<người mua> đã mua [Tên vật phẩm] của bạn`), bộ đếm giảm 1.

Nếu mod chưa được đồng bộ, lệnh `/ah sell <giá>` sẽ bị chặn an toàn và hiện hướng dẫn chạy `/sellmod listings <0-15>`. Các yêu cầu đăng bán chờ xác nhận tự hết hạn sau 120 giây nếu không nhận được tin đăng bán thành công.

## Thông báo

- Sau khi KingMC xác nhận đăng bán: hiện tên vật phẩm, số lượng và giá.
- Khi có người mua: hiện tên người mua và vật phẩm.
- Nếu dòng `Bạn nhận được: $...` đến riêng sau thông báo mua hàng, mod hiện thêm thông báo số tiền nhận được.

## Giới hạn đã biết

`/order`, `/ah sell <giá>` và `/ah sell log <tên>` vẫn là lệnh của server KingMC. Mod không thể tự mở/điều khiển kho đơn hàng hoặc suy ra giá thị trường nếu server thay đổi GUI/lore/command. Việc tự động chọn vật phẩm trong `/order`, phân tích bảng giá GUI và tự đề xuất giá cần thử nghiệm trực tiếp trên KingMC; chưa tuyên bố hoàn tất trong bản nguồn này.

## Build

Dùng JDK 21 và Gradle wrapper:

`./gradlew :1.21.11:build --no-daemon`

JAR dự kiến nằm ở:

`versions/1.21.11/build/libs/sellmod_v2.1.0-1.21.11.jar`

Kho mã nguồn đã có workflow GitHub Actions tại `.github/workflows/build-fabric-1.21.11.yml` để build và xuất JAR artifact khi push lên GitHub hoặc chạy workflow thủ công.
