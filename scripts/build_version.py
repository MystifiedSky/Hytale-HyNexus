"""Use the Gradle build's effective version, including -PreleaseVersion overrides."""
from pathlib import Path
import re

source = (Path(__file__).resolve().parents[1] / "core/build/generated/sources/version"
          / "io/github/mystifiedsky/hynexus/HyNexusVersion.java")
if not source.is_file():
    raise RuntimeError("Run the Gradle build before checking local artifacts")
version = re.search(r'VALUE = "([0-9.]+)"', source.read_text(encoding="utf8"))[1]
