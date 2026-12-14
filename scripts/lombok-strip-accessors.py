import re
from pathlib import Path

roots = [
    Path(r"D:\vita\fangyuan\contract-review\contract-review-service\src\main\java\com\moonligh\contract\persistence\entity"),
    Path(r"D:\vita\fangyuan\contract-review\contract-review-api\src\main\java\com\moonligh\contract\api"),
]

# Remove any public getX/setX/isX method body (simple braces).
method = re.compile(
    r"(?ms)^\s*(?:/\*\*.*?\*/\s*)?public\s+(?:static\s+)?"
    r"(?:[\w.<>,\s\[\]]+)\s+(?:get|set|is)[A-Z]\w*\s*\([^;]*?\)\s*\{(?:[^{}]|\{[^{}]*\})*\}\s*"
)

changed = 0
for root in roots:
    for path in root.rglob("*.java"):
        text = path.read_text(encoding="utf-8")
        if "@Getter" not in text and "@Setter" not in text:
            continue
        new = method.sub("", text)
        new = re.sub(r"\n{3,}", "\n\n", new)
        # ensure class ends cleanly
        new = re.sub(r"\n+\}\s*$", "\n}\n", new)
        if new != text:
            path.write_text(new, encoding="utf-8", newline="\n")
            changed += 1
            print(path)

print(f"stripped={changed}")
