"""Read one set of trusted Pipeline readiness targets and probe each once."""
import os
import socket
import sys
import urllib.error
import urllib.parse
import urllib.request


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def parse(raw):
    target = urllib.parse.urlsplit(raw)
    if (target.scheme not in ("http", "https", "tcp") or not target.hostname
            or target.username is not None or target.password is not None
            or target.fragment or any(c.isspace() for c in raw)):
        raise ValueError("Invalid readiness target")
    port = target.port
    if port == 0 or (target.scheme == "tcp" and
                     (port is None or target.path or target.query)):
        raise ValueError("Invalid port or TCP target")
    return raw, target


def ready(raw, parsed, opener):
    try:
        if parsed.scheme == "tcp":
            with socket.create_connection((parsed.hostname, parsed.port), timeout=2):
                return True
        with opener.open(raw, timeout=2) as response:
            return 200 <= response.status < 300
    except urllib.error.HTTPError as error:
        error.close()
        return False
    except OSError:
        return False


def main():
    lines = os.environ.get("TOOLKIT_READINESS_TARGETS", "").splitlines()
    try:
        if not 1 <= len(lines) <= 16:
            raise ValueError("Invalid number of readiness targets")
        targets = [parse(raw) for raw in lines]
    except ValueError:
        print("Readiness target configuration is invalid", file=sys.stderr)
        return 2
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())
    failed = [str(i) for i, (raw, parsed) in enumerate(targets, 1)
              if not ready(raw, parsed, opener)]
    if failed:
        print("Not ready (target indices): " + ", ".join(failed))
    return int(bool(failed))


if __name__ == "__main__":
    sys.exit(main())
