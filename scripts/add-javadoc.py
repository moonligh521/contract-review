import re
from pathlib import Path

paths = list(Path(r"D:\vita\fangyuan\contract-review\contract-review-service\src\main\java\com\moonligh\contract\web").glob("*.java"))
paths += list(Path(r"D:\vita\fangyuan\contract-review\contract-review-service\src\main\java\com\moonligh\contract\service").rglob("*.java"))

CLASS_SUMMARY = {
    "ReviewController": "审查、修订、签核与导出的 HTTP 入口。",
    "MatterController": "事项创建与查询的 HTTP 入口。",
    "DocumentController": "合同文档上传与查询的 HTTP 入口。",
    "AdminLegalBasisController": "法条快照管理端 HTTP 入口。",
    "AdminPlaybookController": "规则包管理端 HTTP 入口。",
    "ControllerSupport": "控制器幂等与账号上下文辅助。",
    "ReviewService": "审查主链路：创建、判定、修订、签核与导出。",
    "MatterService": "事项创建与查询。",
    "DocumentService": "文档上传、解析与查询。",
    "PlaybookService": "规则包校验、发布与查询。",
    "LegalBasisService": "法条快照创建、复核、发布与退役。",
    "IdempotencyService": "写接口幂等开始、回放与完成。",
    "IdempotencyStore": "幂等记录存储端口。",
    "InMemoryIdempotencyStore": "内存幂等存储，供测试与本地。",
    "MybatisIdempotencyStore": "MySQL 幂等存储。",
    "IdempotencyRecord": "幂等记录值对象。",
}


def ensure_class_doc(text: str, name: str) -> str:
    summary = CLASS_SUMMARY.get(name, f"{name}。")
    if re.search(
        rf"/\*\*[\s\S]*?\*/\s*(?:@\w+[^\n]*\n\s*)*public\s+(?:class|record|interface|abstract\s+class)\s+{name}\b",
        text,
    ):
        return text
    return re.sub(
        rf"(?m)^((?:@\w+(?:\([^)]*\))?\s*)*)public\s+(abstract\s+)?(class|record|interface)\s+{name}\b",
        rf"/** {summary} */\n\1public \2\3 {name}",
        text,
        count=1,
    )


METHOD = re.compile(
    r"(?m)^(?P<indent>\s*)(?P<ann>(?:@\w+(?:\([^)]*\))?\s*\n\s*)*)"
    r"public\s+(?!class|record|interface|enum)(?P<sig>[^\n]*?\b(?P<name>[a-z]\w*)\s*\([^;]*\)\s*(?:\{|;))"
)


def ensure_method_docs(text: str) -> str:
    def repl(m: re.Match) -> str:
        start = m.start()
        before = text[:start].rstrip()
        if before.endswith("*/"):
            return m.group(0)
        indent = m.group("indent")
        name = m.group("name")
        if name in {"equals", "hashCode", "toString"}:
            return m.group(0)
        return f"{indent}/** {name}。 */\n{m.group(0)}"

    return METHOD.sub(repl, text)


changed = 0
for path in paths:
    text = path.read_text(encoding="utf-8")
    name = path.stem
    new = ensure_class_doc(text, name)
    new = ensure_method_docs(new)
    if new != text:
        path.write_text(new, encoding="utf-8", newline="\n")
        changed += 1
        print(path.name)

print(f"changed={changed}")
