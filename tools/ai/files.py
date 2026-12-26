"""Fetches files from the public archives, with patience for a server that is busy for a moment."""
import os
import shutil
import time
import urllib.error
import urllib.request

AGENT = {'User-Agent': 'generic-client'}


def read(url, tries=4, wait=60):
    """The bytes of a small file, or None when it does not exist."""
    for attempt in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=AGENT), timeout=wait) as answer:
                return answer.read()
        except urllib.error.HTTPError as problem:
            if problem.code in (403, 404):
                return None
        except OSError:
            pass
        time.sleep(1 + 3 * attempt)
    return None


def keep(url, path, tries=4):
    """Stores a large file on the disk once."""
    if os.path.exists(path):
        return path
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    for attempt in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=AGENT), timeout=120) as answer:
                with open(path + '.part', 'wb') as file:
                    shutil.copyfileobj(answer, file, 1 << 20)
            os.replace(path + '.part', path)
            return path
        except OSError as problem:
            print(f'{url}: {problem}', flush=True)
            time.sleep(5 + 10 * attempt)
    raise SystemExit(f'{url} could not be fetched')
