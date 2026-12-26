"""Compatibility entry point for scripts and imports from the repository root."""
from pathlib import Path
from runpy import run_path

_router = run_path(str(Path(__file__).parent / "code" / "main.py"))
if __name__ == "__main__":
    _router["main"]()
else:
    globals().update({key: value for key, value in _router.items() if not key.startswith("_")})
