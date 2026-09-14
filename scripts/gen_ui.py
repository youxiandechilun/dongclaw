# -*- coding: utf-8 -*-
"""dongclaw UI mockup generator (gpt-image-2)."""
import argparse
import base64
import json
import os
import sys
import time
import urllib.request
from concurrent.futures import ThreadPoolExecutor

API_BASE = os.environ.get("DONGCLAW_IMG_BASE", "https://global.tongyuye.com/v1")
API_KEY = os.environ.get("DONGCLAW_IMG_KEY", "")
MODEL = "gpt-image-2"
SIZE = "1536x1024"


def generate(prompt, out_path, retries=3):
    body = json.dumps(
        {"model": MODEL, "prompt": prompt, "size": SIZE, "n": 1}
    ).encode("utf-8")
    last = None
    for attempt in range(1, retries + 1):
        try:
            req = urllib.request.Request(
                API_BASE + "/images/generations",
                data=body,
                headers={
                    "Authorization": "Bearer " + API_KEY,
                    "Content-Type": "application/json",
                },
            )
            with urllib.request.urlopen(req, timeout=600) as resp:
                payload = json.loads(resp.read().decode("utf-8"))
            item = payload["data"][0]
            if item.get("b64_json"):
                raw = base64.b64decode(item["b64_json"])
            else:
                with urllib.request.urlopen(item["url"], timeout=600) as r2:
                    raw = r2.read()
            os.makedirs(os.path.dirname(out_path), exist_ok=True)
            with open(out_path, "wb") as fh:
                fh.write(raw)
            return True, os.path.basename(out_path), len(raw)
        except Exception as exc:  # noqa: BLE001
            last = exc
            if attempt < retries:
                time.sleep(5 * attempt)
    return False, os.path.basename(out_path), str(last)


def run(jobs, workers=4):
    ok, bad = [], []
    with ThreadPoolExecutor(max_workers=workers) as pool:
        futures = [pool.submit(generate, p, o) for p, o in jobs]
        for fut in futures:
            success, name, info = fut.result()
            print(("OK   " if success else "FAIL ") + name + "  " + str(info), flush=True)
            (ok if success else bad).append(name)
    print("\ndone: %d ok, %d failed" % (len(ok), len(bad)))
    if bad:
        print("failed: " + ", ".join(bad))
    return 1 if bad else 0


def load_jobs(spec_path, out_dir, only):
    with open(spec_path, encoding="utf-8") as fh:
        spec = json.load(fh)
    base = spec["base"]
    jobs = []
    for item in spec["items"]:
        if only and item["id"] not in only:
            continue
        prompt = base.replace("{{STYLE}}", item["style"])
        if item.get("extra"):
            prompt = prompt + "\n\n" + item["extra"]
        jobs.append((prompt, os.path.join(out_dir, item["id"] + ".png")))
    return jobs


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--spec", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--only", default="")
    ap.add_argument("--workers", type=int, default=4)
    ap.add_argument("--skip-existing", action="store_true")
    args = ap.parse_args()
    if not API_KEY:
        print("missing DONGCLAW_IMG_KEY")
        return 2
    only = [s.strip() for s in args.only.split(",") if s.strip()]
    jobs = load_jobs(args.spec, args.out, only)
    if args.skip_existing:
        before = len(jobs)
        jobs = [
            (p, o) for p, o in jobs
            if not (os.path.exists(o) and os.path.getsize(o) > 40000)
        ]
        print("skipping %d existing" % (before - len(jobs)), flush=True)
    print("generating %d image(s) -> %s" % (len(jobs), args.out), flush=True)
    return run(jobs, args.workers)


if __name__ == "__main__":
    sys.exit(main())
