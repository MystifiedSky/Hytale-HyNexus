"""Check the built IntelliJ distribution before uploading it to GitHub."""
from io import BytesIO
from pathlib import Path
import sys
from xml.etree import ElementTree
from zipfile import ZipFile

version = sys.argv[1]
with ZipFile("ide/build/distributions/HyNexus.zip") as archive:
    assert archive.testzip() is None
    for path in archive.namelist():
        assert path.startswith("HyNexus/") and ".." not in Path(path).parts, path
        assert Path(path).name.lower() not in {
            "hytaleserver.jar", "assets.zip", "auth.enc", "auth.key", ".env"
        }, path
    for module in ("core", "knowledge", "ide"):
        archive.getinfo(f"HyNexus/lib/{module}-{version}.jar")
    archive.getinfo(f"HyNexus/runtime/agent-{version}.jar")
    repo = "HyNexus/tooling/.hynexus/repository/io/github/mystifiedsky/hynexus"
    for module in ("core", "gradle-plugin"):
        archive.getinfo(f"{repo}/{module}/{version}/{module}-{version}.jar")
    with ZipFile(BytesIO(archive.read(f"HyNexus/lib/ide-{version}.jar"))) as jar:
        plugin = ElementTree.fromstring(jar.read("META-INF/plugin.xml"))
        assert plugin.findtext("id") == "io.github.mystifiedsky.hynexus"
        assert plugin.findtext("name") == "HyNexus"
        assert plugin.findtext("version") == version
        source = ElementTree.parse("ide/src/main/resources/META-INF/plugin.xml")
        description = plugin.findtext("description", "").strip()
        assert description and description == source.findtext("description", "").strip(), (
            "Packaged Marketplace description differs from plugin.xml or is empty"
        )
        logo = ElementTree.fromstring(jar.read("META-INF/pluginIcon.svg"))
        assert logo.get("width") == logo.get("height") == "40"
print(f"Verified HyNexus {version}")
