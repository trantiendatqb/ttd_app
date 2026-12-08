<?php
require_once __DIR__ . '/../../includes/dept_acl.php';
require_once __DIR__ . '/../../includes/security.php';

function mod_admin_view(array $c, string $v, array $q): array {
    session_write_close();
    if (!acl_is_admin($c['user'])) {
        mb_deny('Chỉ Quản trị viên hệ thống mới có quyền truy cập mục này.');
    }
    $tabs = ['users' => 'Người dùng', 'departments' => 'Phòng ban', 'audit' => 'Nhật ký'];
    $tab = isset($tabs[$v]) ? $v : 'users';
    $rows = [];
    if ($tab === 'departments') {
        foreach ($c['pdo']->query("SELECT id, dept_key, name, description FROM departments ORDER BY id ASC")->fetchAll() as $d) {
            $rows[] = [(string)$d['id'], (string)$d['dept_key'], (string)$d['name'], (string)($d['description'] ?? '')];
        }
        return mb_screen('Quản trị — Phòng ban', [
            mb_table(['ID', 'Mã', 'Tên phòng ban', 'Mô tả'], $rows, 'Danh sách phòng ban')
        ], mb_tabs($tabs, $tab));
    }
    if ($tab === 'audit') {
        foreach ($c['pdo']->query("SELECT id, action, target_type, detail, created_at FROM audit_logs ORDER BY id DESC LIMIT 40")->fetchAll() as $a) {
            $rows[] = [(string)$a['id'], (string)($a['action'] ?? ''), (string)($a['target_type'] ?? ''), (string)($a['detail'] ?? '')];
        }
        return mb_screen('Quản trị — Nhật ký', [
            mb_table(['ID', 'Hành động', 'Đối tượng', 'Chi tiết'], $rows, 'Nhật ký hệ thống gần đây')
        ], mb_tabs($tabs, $tab));
    }
    foreach ($c['pdo']->query("SELECT id, full_name, email, department, role, status FROM users ORDER BY id DESC LIMIT 40")->fetchAll() as $u) {
        $rows[] = [(string)$u['id'], (string)$u['full_name'], (string)$u['email'], (string)($u['department'] ?? '') . ' · ' . (string)$u['role'] . ' (' . (string)$u['status'] . ')'];
    }
    return mb_screen('Quản trị — Người dùng', [
        mb_table(['ID', 'Họ tên', 'Email', 'Phòng / Quyền / Trạng thái'], $rows, 'Danh sách tài khoản')
    ], mb_tabs($tabs, $tab));
}
