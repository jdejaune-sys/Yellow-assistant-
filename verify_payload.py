"""Check that the installable distribution contains exactly the compiled payload."""
import sys
import zipfile

def payload(path):
    with zipfile.ZipFile(path) as archive:
        return {name: archive.read(name) for name in archive.namelist()
                if not name.startswith("META-INF/")}

if payload(sys.argv[1]) != payload(sys.argv[2]):
    sys.exit("Le contenu de la distribution diffère de la compilation.")
