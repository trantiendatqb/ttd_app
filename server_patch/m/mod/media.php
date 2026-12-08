<?php
require_once __DIR__ . '/../../includes/media_helpers.php';

function mod_media_view(array $c, string $v, array $q): array {
    session_write_close();
    $items = [];
    try {
        $st = $c['pdo']->query("SELECT id, title, category, created_at FROM media_items ORDER BY id DESC LIMIT 30");
        foreach ($st->fetchAll() as $m) {
            $items[] = mb_item((string)($m['title'] ?? ''), (string)($m['category'] ?? 'Truyền thông'), ['meta' => mb_dt((string)($m['created_at'] ?? ''))]);
        }
    } catch (Throwable $e) {
    }
    return mb_screen('Truyền thông', [
        mb_stats([mb_stat('Kênh truyền thông', count($items), 'info')]),
        mb_list($items, 'Thư viện & tin truyền thông', 'Chưa có mục truyền thông nào.'),
    ]);
}
