<?php
require_once __DIR__ . '/../../includes/calendar_helpers.php';

function mod_cal_view(array $c, string $v, array $q): array {
    session_write_close();
    $from = preg_match('/^\d{4}-\d{2}-\d{2}$/', (string)($q['from'] ?? '')) ? (string)$q['from'] : date('Y-m-01');
    $to = preg_match('/^\d{4}-\d{2}-\d{2}$/', (string)($q['to'] ?? '')) ? (string)$q['to'] : date('Y-m-t');
    $r = cal_range($c['pdo'], $c['user'], $from, $to, ['scope' => (string)($q['scope'] ?? 'mine')]);
    $items = [];
    foreach ($r['items'] as $it) {
        $items[] = mb_item(
            (string)($it['title'] ?? 'Công việc'),
            'Từ ' . mb_date((string)($it['start_date'] ?? '')) . ' đến ' . mb_date((string)($it['due_date'] ?? '')),
            ['badge' => (string)($it['status'] ?? ''), 'meta' => (string)($it['category'] ?? '')]
        );
    }
    return mb_screen('Lịch & Công việc', [
        mb_form([
            mb_field('from', 'Từ ngày', 'date', ['value' => $from]),
            mb_field('to', 'Đến ngày', 'date', ['value' => $to]),
        ], mb_go('Lọc lịch', 'home'), 'Khoảng thời gian'),
        mb_list($items, 'Danh sách lịch & công việc', 'Không có lịch nào trong khoảng thời gian này.'),
    ]);
}
