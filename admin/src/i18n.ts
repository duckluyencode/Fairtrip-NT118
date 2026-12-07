import polyglotI18nProvider from 'ra-i18n-polyglot';
import englishMessages from 'ra-language-english';
import type { TranslationMessages } from 'react-admin';

// Vietnamese for the screens this web-admin uses; anything not listed stays in English.
const vi = {
  ...englishMessages,
  ra: {
    ...englishMessages.ra,
    action: {
      ...englishMessages.ra.action,
      save: 'Lưu',
      delete: 'Xóa',
      edit: 'Sửa',
      cancel: 'Hủy',
      confirm: 'Xác nhận',
      refresh: 'Tải lại',
      export: 'Xuất CSV',
      back: 'Quay lại',
      list: 'Danh sách',
      show: 'Xem',
      sort: 'Sắp xếp',
    },
    auth: {
      ...englishMessages.ra.auth,
      username: 'Email hoặc số điện thoại',
      password: 'Mật khẩu',
      sign_in: 'Đăng nhập',
      sign_in_error: 'Đăng nhập thất bại',
      logout: 'Đăng xuất',
      user_menu: 'Tài khoản',
    },
    page: {
      ...englishMessages.ra.page,
      dashboard: 'Thống kê',
      list: '%{name}',
      edit: '%{name} #%{id}',
      empty: 'Chưa có %{name}',
      loading: 'Đang tải',
      error: 'Có lỗi xảy ra',
      not_found: 'Không tìm thấy',
    },
    navigation: {
      ...englishMessages.ra.navigation,
      no_results: 'Không có dữ liệu',
      page_rows_per_page: 'Số dòng mỗi trang:',
      page_range_info: '%{offsetBegin}-%{offsetEnd} trên %{total}',
      next: 'Sau',
      previous: 'Trước',
    },
    message: {
      ...englishMessages.ra.message,
      are_you_sure: 'Bạn chắc chắn chứ?',
      delete_title: 'Xóa %{name} #%{id}',
      delete_content: 'Bạn chắc chắn muốn xóa mục này?',
      invalid_form: 'Dữ liệu chưa hợp lệ, xem lại các ô báo lỗi',
    },
    notification: {
      ...englishMessages.ra.notification,
      updated: 'Đã lưu',
      deleted: 'Đã xóa',
      http_error: 'Không kết nối được server',
      logged_out: 'Phiên đăng nhập đã hết, hãy đăng nhập lại',
    },
    validation: {
      ...englishMessages.ra.validation,
      required: 'Bắt buộc',
      minValue: 'Tối thiểu %{min}',
    },
  },
} as TranslationMessages;

export const i18nProvider = polyglotI18nProvider(() => vi, 'vi');
