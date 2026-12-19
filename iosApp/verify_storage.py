"""Debug版を3回起動し、RoomとDataStoreの永続化を検証する。"""

import asyncio
import os
import secrets


async def launch(phase, token):
    """前のプロセスを終了し、今回の検証が完了したことを標準出力で確認する。"""
    process = await asyncio.create_subprocess_exec(
        "xcrun", "simctl", "launch", "--console", "--terminate-running-process",
        "booted", "com.websarva.slevo.verify",
        env={
            **os.environ,
            "SIMCTL_CHILD_SLEVO_STORAGE_PROBE": phase,
            "SIMCTL_CHILD_SLEVO_STORAGE_TOKEN": token,
        },
        stdout=asyncio.subprocess.PIPE,
    )
    try:
        async for raw in process.stdout:
            line = raw.decode(errors="replace").strip()
            if line == f"SLEVO_STORAGE_OK {phase} {token}":
                print(f"{phase}: OK")
                return
            if line.startswith("SLEVO_STORAGE_ERROR"):
                raise RuntimeError(line)
        raise RuntimeError(f"{phase}: 検証完了前にアプリが終了しました")
    finally:
        if process.returncode is None:
            process.terminate()
        await process.wait()


async def main():
    """前回の値で誤って成功しないよう、実行ごとに識別子を変える。"""
    token = secrets.token_hex(12)
    for phase in ("save", "restore", "verify"):
        await asyncio.wait_for(launch(phase, token), timeout=30)


if __name__ == "__main__":
    asyncio.run(main())
