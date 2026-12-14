import re
from pathlib import Path

roots = [
    Path(r"D:\vita\fangyuan\contract-review\contract-review-service\src\main\java\com\moonligh\contract\persistence\entity"),
    Path(r"D:\vita\fangyuan\contract-review\contract-review-api\src\main\java\com\moonligh\contract\api"),
]

skip_names = {"CodeEnum", "EnumCodes"}

accessor = re.compile(
    r"\n(?:\s*/\*\*[^*]*\*+(?:[^/*][^*]*\*+)*/\s*)?\s*public\s+(?:static\s+)?(?:final\s+)?"
    r"(?:[\w.<>,\s\[\]]+)\s+(?:get|set|is)[A-Z]\w*\s*\([^;{}]*\)\s*\{(?:[^{}]|\{[^{}]*\})*\}\s*",
    re.M,
)


def should_convert(path: Path, text: str) -> bool:
    if path.suffix != ".java":
        return False
    name = path.stem
    if name in skip_names:
        return False
    if "enum " in text and re.search(r"\benum\s+" + re.escape(name), text):
        return False
    if re.search(r"\brecord\s+" + re.escape(name), text):
        return False
    if re.search(r"\binterface\s+" + re.escape(name), text):
        return False
    if "public void set" not in text and not re.search(r"public \w+ get[A-Z]", text):
        return False
    return True


changed = []
for root in roots:
    for path in root.rglob("*.java"):
        text = path.read_text(encoding="utf-8")
        if not should_convert(path, text):
            continue
        new = accessor.sub("\n", text)
        new = re.sub(r"\n{3,}", "\n\n", new)
        if "lombok.Getter" not in new and "@Getter" not in new:
            m = re.match(r"(package\s+[\w.]+;\s*)", new)
            if not m:
                continue
            insert = m.group(1) + "\nimport lombok.Getter;\nimport lombok.Setter;\n"
            new = insert + new[m.end() :]
        if "@Getter" not in new:
            new = re.sub(
                r"(?m)^((?:/\*\*[\s\S]*?\*/\s*)?(?:@\w+(?:\([^)]*\))?\s*)*)public\s+class\s+",
                r"\1@Getter\n@Setter\npublic class ",
                new,
                count=1,
            )
        if new != text:
            path.write_text(new, encoding="utf-8", newline="\n")
            changed.append(str(path))

print(f"changed={len(changed)}")
for c in changed:
    print(c)
