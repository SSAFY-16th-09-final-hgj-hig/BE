"""k6 --summary-export 결과를 API별 표로 출력한다. 파일을 두 개 주면 전후 비교를 출력한다.

    python3 perf/report.py perf/results/00-baseline.json
    python3 perf/report.py perf/results/00-baseline.json perf/results/01-batch-fetch.json
"""
import json
import sys

ORDER = ['trips', 'trip', 'items', 'allowance', 'tax-estimate', 'tax-split', 'receipts', 'exchange-rate']


def load(path):
    metrics = json.load(open(path))['metrics']
    rows = {}
    for name in ORDER:
        m = metrics.get(f'http_req_duration{{name:{name}}}')
        if m:
            rows[name] = m
    total = metrics['http_req_duration']
    rps = metrics['http_reqs']['rate']
    failed = metrics['http_req_failed']['value']
    return rows, total, rps, failed


def single(path):
    rows, total, rps, failed = load(path)
    print(f'{"API":14} {"avg":>8} {"p50":>8} {"p95":>8} {"p99":>8}  (ms)')
    for name, m in rows.items():
        print(f'{name:14} {m["avg"]:8.1f} {m["p(50)"]:8.1f} {m["p(95)"]:8.1f} {m["p(99)"]:8.1f}')
    print(f'{"전체":13} {total["avg"]:8.1f} {total["p(50)"]:8.1f} {total["p(95)"]:8.1f} {total["p(99)"]:8.1f}')
    print(f'처리량 {rps:.0f} req/s, 실패율 {failed * 100:.2f}%')


def compare(before_path, after_path):
    before, bt, brps, _ = load(before_path)
    after, at, arps, afailed = load(after_path)
    print(f'{"API":14} {"p95 전":>9} {"p95 후":>9} {"변화":>7}   {"avg 전":>8} {"avg 후":>8}')
    for name in ORDER:
        if name in before and name in after:
            b, a = before[name], after[name]
            print(f'{name:14} {b["p(95)"]:9.1f} {a["p(95)"]:9.1f} {(a["p(95)"] / b["p(95)"] - 1) * 100:6.0f}%'
                  f'   {b["avg"]:8.1f} {a["avg"]:8.1f}')
    print(f'{"전체":13} {bt["p(95)"]:9.1f} {at["p(95)"]:9.1f} {(at["p(95)"] / bt["p(95)"] - 1) * 100:6.0f}%'
          f'   {bt["avg"]:8.1f} {at["avg"]:8.1f}')
    print(f'처리량 {brps:.0f} -> {arps:.0f} req/s ({(arps / brps - 1) * 100:+.0f}%), 실패율 {afailed * 100:.2f}%')


if __name__ == '__main__':
    if len(sys.argv) == 3:
        compare(sys.argv[1], sys.argv[2])
    else:
        single(sys.argv[1])
