<?php
require_once __DIR__ . '/../../includes/lookup_helpers.php';

function mod_lookup_view(array $c, string $v, array $q): array {
    session_write_close();
    $kw = mb_s($q['q'] ?? '');
    $rows = [];
    if ($kw !== '') {
        $like = '%' . $kw . '%';
        $st = $c['pdo']->prepare("SELECT id, title, code, status, updated_at FROM lookup_records WHERE title LIKE ? OR code LIKE ? ORDER BY id DESC LIMIT 40");
        try {
            $st->execute([$like, $like]);
            foreach ($st->fetchAll() as $r) {
                $rows[] = [(string)($r['code'] ?? ''), (string)($r['title'] ?? ''), (string)($r['status'] ?? ''), mb_date((string)($r['updated_at'] ?? ''))];
            }
        } catch (Throwable $e) {
        }
    }
    return mb_screen('Tra cứu công khai', [
        mb_form([
            mb_field('q', 'Từ khóa tra cứu', 'text', ['value' => $kw]),
        ], mb_go('Tra cứu', 'home'), 'Tìm kiếm hồ sơ / mã tra cứu'),
        mb_table(['Mã', 'Nội dung', 'Trạng thái', 'Cập nhật'], $rows, 'Kết quả tra cứu'),
    ]);
}
