<?php
require_once __DIR__ . '/../../includes/security.php';

function mod_profile_view(array $c, string $v, array $q): array {
    session_write_close();
    $u = $c['user'];
    return mb_screen('Hồ sơ cá nhân', [
        mb_kv([
            'Họ và tên' => (string)($u['full_name'] ?? ''),
            'Email nội bộ' => (string)($u['email'] ?? ''),
            'Mã nhân viên' => (string)($u['employee_code'] ?? '—'),
            'Phòng ban' => (string)($u['department'] ?? '—'),
            'Chức danh' => (string)($u['job_title'] ?? '—'),
            'Số điện thoại' => (string)($u['phone'] ?? '—'),
            'Vai trò' => (string)($u['role'] ?? 'user'),
        ], 'Thông tin tài khoản'),
        mb_form([
            mb_field('phone', 'Số điện thoại', 'text', ['value' => (string)($u['phone'] ?? '')]),
            mb_field('bio', 'Giới thiệu ngắn', 'textarea', ['value' => (string)($u['bio'] ?? '')]),
        ], mb_post('Cập nhật hồ sơ', 'save_profile'), 'Cập nhật thông tin'),
    ]);
}

function mod_profile_act(array $c, string $a, array $in): array {
    if ($a === 'save_profile') {
        $phone = mb_substr(mb_s($in['phone'] ?? ''), 0, 30);
        $bio = mb_substr(mb_s($in['bio'] ?? ''), 0, 255);
        $st = $c['pdo']->prepare("UPDATE users SET phone = ?, bio = ? WHERE id = ?");
        $st->execute([$phone !== '' ? $phone : null, $bio !== '' ? $bio : null, $c['uid']]);
        if (function_exists('write_audit_log')) {
            write_audit_log($c['uid'], $c['uid'], 'profile_update', 'user', (string)$c['uid'], 'Cập nhật hồ sơ từ ứng dụng Android.');
        }
        return ['msg' => 'Đã cập nhật hồ sơ cá nhân.', 'reload' => true];
    }
    mb_err('Thao tác không hợp lệ.');
}
