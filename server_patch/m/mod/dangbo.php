<?php
require_once __DIR__ . '/../../includes/dangbo_helpers.php';

function mod_dangbo_view(array $c, string $v, array $q): array {
    session_write_close();
    if (function_exists('dangbo_can_access') && !dangbo_can_access($c['pdo'], $c['user'])) {
        mb_deny('Tài khoản chưa được cấp quyền truy cập phân hệ Đảng bộ.');
    }
    $items = [];
    try {
        $st = $c['pdo']->query("SELECT id, title, category, created_at FROM dangbo_posts ORDER BY id DESC LIMIT 30");
        foreach ($st->fetchAll() as $p) {
            $items[] = mb_item((string)($p['title'] ?? ''), (string)($p['category'] ?? 'Đảng bộ'), ['meta' => mb_dt((string)($p['created_at'] ?? ''))]);
        }
    } catch (Throwable $e) {
    }
    return mb_screen('Đảng bộ', [
        mb_stats([mb_stat('Chuyên mục', 'Đảng bộ', 'info')]),
        mb_list($items, 'Văn bản & sinh hoạt Đảng bộ', 'Chưa có dữ liệu Đảng bộ.'),
    ]);
}
