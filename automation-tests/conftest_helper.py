# -*- coding: utf-8 -*-
"""
自动化测试公共辅助模块：
- 从 Constant.java 动态读取测试用 JWT 密钥，使用标准库签发合法/异常 HS256 Token（不修改生产鉴权流程）
- 管理临时隔离测试账号与测试产生的文章/分类/标签清理，保证测后数据库洁净
"""
import base64
import hashlib
import hmac
import json
import os
import re
import time
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

import pymysql
import requests

PROJECT_ROOT = Path(__file__).resolve().parent.parent
BASE_URL = os.environ.get("BLOG_BASE_URL", "http://localhost:8080").rstrip("/")
DB_HOST = os.environ.get("BLOG_DB_HOST", "127.0.0.1")
DB_PORT = int(os.environ.get("BLOG_DB_PORT", "3306"))
DB_USER = os.environ.get("BLOG_DB_USER", "root")
DB_PASS = os.environ.get("BLOG_DB_PASS", "root")
DB_NAME = os.environ.get("BLOG_DB_NAME", "java_blos_spring")


def load_jwt_secret() -> str:
    env_secret = os.environ.get("BLOG_TEST_JWT_SECRET")
    if env_secret:
        return env_secret
    const_path = PROJECT_ROOT / "src/main/java/com/bit/springblogdemo/common/constant/Constant.java"
    text = const_path.read_text(encoding="utf-8")
    m = re.search(r'JWT_SECRET\s*=\s*"([^"]+)"', text)
    if not m:
        raise RuntimeError("无法从 Constant.java 解析 JWT_SECRET")
    return m.group(1)


def _b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def mint_jwt(
    user_id: int,
    user_name: str,
    secret: Optional[str] = None,
    exp_offset_sec: int = 3600,
    alg: str = "HS256",
) -> str:
    """使用纯 Python 标准库构造标准 JWT（支持正常、过期、错签、alg=none 用例）"""
    now = int(time.time())
    header = {"alg": alg, "typ": "JWT"}
    payload = {
        "userId": user_id,
        "userName": user_name,
        "iat": now,
        "exp": now + exp_offset_sec,
    }
    signing_input = (
        f"{_b64url(json.dumps(header, separators=(',', ':')).encode())}."
        f"{_b64url(json.dumps(payload, separators=(',', ':')).encode())}"
    )
    if alg.lower() == "none":
        return f"{signing_input}."
    key = (secret if secret is not None else load_jwt_secret()).encode("utf-8")
    sig = hmac.new(key, signing_input.encode("ascii"), hashlib.sha256).digest()
    return f"{signing_input}.{_b64url(sig)}"


def encrypt_md5_salted(plain: str) -> str:
    """与服务端 MD5Utils.encrypt 一致的 32位盐 + 32位MD5(salt+plain) 算法"""
    salt = os.urandom(16).hex()
    digest = hashlib.md5((salt + plain).encode("utf-8")).hexdigest()
    return salt + digest


def db_connect():
    return pymysql.connect(
        host=DB_HOST,
        port=DB_PORT,
        user=DB_USER,
        password=DB_PASS,
        database=DB_NAME,
        charset="utf8mb4",
        autocommit=True,
        cursorclass=pymysql.cursors.DictCursor,
    )


def create_temp_user(user_name: str, plain_password: str, nickname: str = "测试用户") -> Tuple[int, str]:
    """在数据库中插入隔离测试账号并返回 (user_id, valid_jwt_token)"""
    hashed = encrypt_md5_salted(plain_password)
    with db_connect() as conn:
        with conn.cursor() as cur:
            cur.execute("DELETE FROM user_info WHERE user_name = %s", (user_name,))
            cur.execute(
                "INSERT INTO user_info (user_name, password, nickname, github_url, bio, delete_flag) "
                "VALUES (%s, %s, %s, %s, %s, 0)",
                (user_name, hashed, nickname, "https://github.com/test-demo", "自动化测试临时账号"),
            )
            uid = cur.lastrowid
    return uid, mint_jwt(uid, user_name)


def auth_headers(token: str) -> Dict[str, str]:
    return {"Authorization": f"Bearer {token}", "Content-Type": "application/json"}


def reset_to_clean_baseline() -> Dict[str, int]:
    """清理全部非预置测试数据（保留 id<=2 用户、id<=8 示例文章、id<=5 分类、id<=16 标签），重置自增主键"""
    with db_connect() as conn:
        with conn.cursor() as cur:
            cur.execute("DELETE FROM blog_tag WHERE blog_id > 8 OR tag_id > 16")
            cur.execute("DELETE FROM blog_info WHERE id > 8")
            cur.execute("DELETE FROM tag_info WHERE id > 16")
            cur.execute("DELETE FROM category_info WHERE id > 5")
            cur.execute("DELETE FROM user_info WHERE id > 2")
            cur.execute("ALTER TABLE user_info AUTO_INCREMENT = 3")
            cur.execute("ALTER TABLE blog_info AUTO_INCREMENT = 9")
            cur.execute("ALTER TABLE category_info AUTO_INCREMENT = 6")
            cur.execute("ALTER TABLE tag_info AUTO_INCREMENT = 17")
            cur.execute("ALTER TABLE blog_tag AUTO_INCREMENT = 25")
            counts = {}
            for tbl in ("user_info", "blog_info", "category_info", "tag_info", "blog_tag"):
                cur.execute(f"SELECT COUNT(*) AS c FROM {tbl}")
                counts[tbl] = int(cur.fetchone()["c"])
    return counts


def snapshot_seed_view_counts() -> Dict[int, int]:
    with db_connect() as conn:
        with conn.cursor() as cur:
            cur.execute("SELECT id, view_count FROM blog_info WHERE id <= 8 ORDER BY id")
            return {int(r["id"]): int(r["view_count"]) for r in cur.fetchall()}


def restore_seed_view_counts(snapshot: Dict[int, int]) -> None:
    with db_connect() as conn:
        with conn.cursor() as cur:
            for bid, vc in snapshot.items():
                cur.execute(
                    "UPDATE blog_info SET view_count = %s, update_time = update_time WHERE id = %s",
                    (vc, bid),
                )


def assert_api_ok(resp: requests.Response) -> Any:
    assert resp.status_code == 200, f"期望 HTTP 200，实际 {resp.status_code}，body={resp.text[:300]}"
    body = resp.json()
    assert body.get("code") == 200, f"期望业务码 200，实际 {body}"
    return body.get("data")
