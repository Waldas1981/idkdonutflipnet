"""Check the distribution boundary; this is not a whole-program security audit."""
import json
from pathlib import Path
from zipfile import ZipFile

jars = list(Path("build/libs").glob("DonutSmp-*.jar"))
assert len(jars) == 1, f"Expected one mod JAR, got {jars}"
with ZipFile(jars[0]) as jar:
    names = jar.namelist()
    meta = json.loads(jar.read("fabric.mod.json"))
    assert meta["environment"] == "client"
    assert meta["entrypoints"] == {"client": ["com.donutsmp.client.DonutClient"]}
    assert not any(meta.get(k) for k in ("jars", "mixins", "languageAdapters", "accessWidener", "accessTweaker"))
    assert all(name.startswith("com/donutsmp/client/") for name in names if name.endswith(".class"))
    assert not any(name.endswith((".jar", ".exe", ".so", ".dll", ".dylib")) for name in names)
    assert not any("gametest" in name.lower() for name in names), "Test classes must not ship"
    for file in ("ControlF-MIT.txt", "FabricMC-Apache-2.0.txt", "NOTICE-DonutSmp.txt"):
        assert jar.read(f"META-INF/licenses/{file}").strip(), f"Missing notice: {file}"
print("DonutSmp JAR contents and notices passed")
