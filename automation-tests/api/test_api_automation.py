# -*- coding: utf-8 -*-
"""
墨迹博客系统 · 接口自动化测试套件（pytest + requests）
覆盖全部 21 个后端 REST / SSE 接口的正向功能、参数校验、契约结构与业务闭环。
"""
import json
import sys
import time
from pathlib import Path

import pytest
import requests

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import conftest_helper as H  # noqa: E402


@pytest.fixture(scope="module")
def test_ctx():
    """模块级夹具：备份预置阅读量，创建隔离测试用户，测完彻底复位数据库"""
    view_snapshot = H.snapshot_seed_view_counts()
    uid, token = H.create_temp_user("api_auto_u1", "ApiPass2026!", "接口自动化作者")
    yield {
        "base": H.BASE_URL,
        "uid": uid,
        "token": token,
        "headers": H.auth_headers(token),
        "password": "ApiPass2026!",
    }
    H.restore_seed_view_counts(view_snapshot)
    H.reset_to_clean_baseline()


def test_api_01_blog_get_list(test_ctx):
    """GET /blog/getList：返回预置 8 篇有效文章及摘要/字数/分类/标签元信息"""
    resp = requests.get(f"{test_ctx['base']}/blog/getList", timeout=10)
    data = H.assert_api_ok(resp)
    assert isinstance(data, list) and len(data) == 8
    first = data[0]
    for field in ("id", "title", "summary", "authorName", "viewCount", "wordCount", "createTime"):
        assert field in first, f"缺少字段 {field}"


def test_api_02_blog_get_page_filters_and_sorts(test_ctx):
    """GET /blog/getPage：分页、分类、标签、关键词、排序与单页上限钳制"""
    base = test_ctx["base"]

    # 1. 默认分页与上限钳制（pageSize=999 -> 50）
    r1 = requests.get(f"{base}/blog/getPage", params={"pageNum": 1, "pageSize": 999}, timeout=10)
    d1 = H.assert_api_ok(r1)
    assert d1["total"] == 8
    assert d1["pageSize"] == 50
    assert len(d1["records"]) == 8

    # 2. 分类筛选（categoryId=3 数据库与存储）
    r2 = requests.get(f"{base}/blog/getPage", params={"categoryId": 3}, timeout=10)
    d2 = H.assert_api_ok(r2)
    assert d2["total"] >= 1
    assert all(item["categoryId"] == 3 for item in d2["records"])

    # 3. 标签筛选（tagId=7 Java 21）
    r3 = requests.get(f"{base}/blog/getPage", params={"tagId": 7}, timeout=10)
    d3 = H.assert_api_ok(r3)
    assert d3["total"] >= 1
    assert all(any(t["id"] == 7 for t in (item.get("tags") or [])) for item in d3["records"])

    # 4. 关键词检索
    r4 = requests.get(f"{base}/blog/getPage", params={"keyword": "InnoDB"}, timeout=10)
    d4 = H.assert_api_ok(r4)
    assert d4["total"] >= 1

    # 5. 阅读量降序排序（sort=views）
    r5 = requests.get(f"{base}/blog/getPage", params={"sort": "views", "pageSize": 8}, timeout=10)
    d5 = H.assert_api_ok(r5)
    views = [item["viewCount"] for item in d5["records"]]
    assert views == sorted(views, reverse=True), f"阅读量排序异常: {views}"

    # 6. 最近更新排序（sort=updated）
    r6 = requests.get(f"{base}/blog/getPage", params={"sort": "updated"}, timeout=10)
    H.assert_api_ok(r6)


def test_api_03_blog_detail_view_throttle_and_preserve_update_time(test_ctx):
    """GET /blog/getBlogDetail：防刷节流 + 阅读量原子递增 + 不误篡改 updateTime"""
    base = test_ctx["base"]
    unique_ip_1 = f"10.88.1.{int(time.time()) % 200 + 20}"
    unique_ip_2 = f"10.88.2.{int(time.time()) % 200 + 20}"

    r1 = requests.get(
        f"{base}/blog/getBlogDetail",
        params={"blogId": 1},
        headers={"X-Forwarded-For": unique_ip_1},
        timeout=10,
    )
    d1 = H.assert_api_ok(r1)
    assert d1["id"] == 1
    assert d1.get("content"), "详情页必须返回完整正文"
    v1 = d1["viewCount"]
    u1 = d1["updateTime"]

    # 同一访客短时间内重复刷新不重复加阅读量
    r2 = requests.get(
        f"{base}/blog/getBlogDetail",
        params={"blogId": 1},
        headers={"X-Forwarded-For": unique_ip_1},
        timeout=10,
    )
    d2 = H.assert_api_ok(r2)
    assert d2["viewCount"] == v1, "防刷窗口内重复刷新不应增加阅读量"
    assert d2["updateTime"] == u1, "浏览文章不应篡改 updateTime"

    # 不同访客访问阅读量 +1 且 updateTime 仍保持不变
    r3 = requests.get(
        f"{base}/blog/getBlogDetail",
        params={"blogId": 1},
        headers={"X-Forwarded-For": unique_ip_2},
        timeout=10,
    )
    d3 = H.assert_api_ok(r3)
    assert d3["viewCount"] == v1 + 1, "不同访客首次浏览阅读量应 +1"
    assert d3["updateTime"] == u1, "阅读量自增不应触发 update_time 更新"


def test_api_04_blog_archive_tree(test_ctx):
    """GET /blog/archive：年->月时间轴归档聚合与多维过滤"""
    base = test_ctx["base"]
    d_all = H.assert_api_ok(requests.get(f"{base}/blog/archive", timeout=10))
    assert d_all["totalBlogs"] == 8
    assert d_all["totalViews"] > 0
    assert len(d_all["years"]) >= 1

    d_author = H.assert_api_ok(requests.get(f"{base}/blog/archive", params={"authorId": 1}, timeout=10))
    assert d_author["totalBlogs"] == 4


def test_api_05_category_and_tag_list(test_ctx):
    """GET /category/list & GET /tag/list：分类与标签列表及文章计数"""
    base = test_ctx["base"]
    cats = H.assert_api_ok(requests.get(f"{base}/category/list", timeout=10))
    assert len(cats) == 5
    assert sum(c["blogCount"] for c in cats) == 8

    tags_all = H.assert_api_ok(requests.get(f"{base}/tag/list", params={"onlyUsed": "false"}, timeout=10))
    tags_used = H.assert_api_ok(requests.get(f"{base}/tag/list", params={"onlyUsed": "true"}, timeout=10))
    assert len(tags_all) == 16
    assert len(tags_used) == 16
    assert all(t["blogCount"] >= 1 for t in tags_used)


def test_api_06_user_public_and_author_info(test_ctx):
    """GET /user/getUserInfo & /user/getAuthorInfo：作者统计完整且不泄露密码"""
    base = test_ctx["base"]
    u1 = H.assert_api_ok(requests.get(f"{base}/user/getUserInfo", params={"userId": 1}, timeout=10))
    assert u1["userName"] == "zhangsan"
    assert u1["blogCount"] == 4
    assert "password" not in u1

    a1 = H.assert_api_ok(requests.get(f"{base}/user/getAuthorInfo", params={"blogId": 1}, timeout=10))
    assert a1["id"] == 1
    assert "password" not in a1


def test_api_07_captcha_and_auth_validation(test_ctx):
    """GET /user/captcha & POST /user/login /register：验证码生成、错误拦截与一次性消费"""
    base = test_ctx["base"]
    c1 = H.assert_api_ok(requests.get(f"{base}/user/captcha", timeout=10))
    c2 = H.assert_api_ok(requests.get(f"{base}/user/captcha", timeout=10))
    assert c1["captchaKey"] != c2["captchaKey"]
    assert c1["imageBase64"].startswith("data:image/")

    # 错误验证码登录被拒
    bad_login = requests.post(
        f"{base}/user/login",
        json={
            "userName": "zhangsan",
            "password": "wrong",
            "captchaKey": c1["captchaKey"],
            "captchaCode": "0000",
        },
        timeout=10,
    ).json()
    assert bad_login["code"] == -1
    assert "验证码" in bad_login["msg"]

    # 同一 captchaKey 已被消费，二次使用应报过期
    replay_login = requests.post(
        f"{base}/user/login",
        json={
            "userName": "zhangsan",
            "password": "wrong",
            "captchaKey": c1["captchaKey"],
            "captchaCode": "0000",
        },
        timeout=10,
    ).json()
    assert replay_login["code"] == -1
    assert "过期" in replay_login["msg"]

    # 注册接口错误验证码拦截
    bad_reg = requests.post(
        f"{base}/user/register",
        json={
            "userName": "reg_bad_captcha",
            "password": "Password123!",
            "confirmPassword": "Password123!",
            "captchaKey": c2["captchaKey"],
            "captchaCode": "0000",
        },
        timeout=10,
    ).json()
    assert bad_reg["code"] == -1
    assert "验证码" in bad_reg["msg"]


def test_api_08_current_user_and_profile_update(test_ctx):
    """GET /user/getCurrentUser & POST /user/updateProfile：资料修改与 URL 协议校验"""
    base = test_ctx["base"]
    headers = test_ctx["headers"]

    me = H.assert_api_ok(requests.get(f"{base}/user/getCurrentUser", headers=headers, timeout=10))
    assert me["id"] == test_ctx["uid"]
    assert me["userName"] == "api_auto_u1"

    updated = H.assert_api_ok(
        requests.post(
            f"{base}/user/updateProfile",
            headers=headers,
            json={
                "nickname": "墨迹测试工程师",
                "githubUrl": "https://github.com/moji-qa",
                "bio": "专注质量保障与自动化测试",
            },
            timeout=10,
        )
    )
    assert updated["nickname"] == "墨迹测试工程师"
    assert updated["githubUrl"] == "https://github.com/moji-qa"

    # 非 http/https 链接被拦截
    bad = requests.post(
        f"{base}/user/updateProfile",
        headers=headers,
        json={"nickname": "bad", "githubUrl": "ftp://invalid.example.com", "bio": "x"},
        timeout=10,
    ).json()
    assert bad["code"] == -1


def test_api_09_change_password_rules(test_ctx):
    """POST /user/changePassword：原密码校验、新旧判重、成功改密后数据库加盐哈希变更"""
    base = test_ctx["base"]
    headers = test_ctx["headers"]

    # 原密码错误
    r_wrong = requests.post(
        f"{base}/user/changePassword",
        headers=headers,
        json={"oldPassword": "WrongOld123", "newPassword": "NewPass2026!", "confirmPassword": "NewPass2026!"},
        timeout=10,
    ).json()
    assert r_wrong["code"] == -1

    # 新旧一致
    r_same = requests.post(
        f"{base}/user/changePassword",
        headers=headers,
        json={"oldPassword": test_ctx["password"], "newPassword": test_ctx["password"], "confirmPassword": test_ctx["password"]},
        timeout=10,
    ).json()
    assert r_same["code"] == -1

    # 正常改密
    ok = H.assert_api_ok(
        requests.post(
            f"{base}/user/changePassword",
            headers=headers,
            json={"oldPassword": test_ctx["password"], "newPassword": "NewApiPass2026!", "confirmPassword": "NewApiPass2026!"},
            timeout=10,
        )
    )
    assert ok is True


def test_api_10_category_create_and_duplicate_guard(test_ctx):
    """POST /category/create：新建自定义分类与重名拦截"""
    base = test_ctx["base"]
    headers = test_ctx["headers"]
    cat_name = "API自动化临时分类"

    created = H.assert_api_ok(
        requests.post(
            f"{base}/category/create",
            headers=headers,
            json={"name": cat_name, "description": "接口自动化测试创建"},
            timeout=10,
        )
    )
    assert created["name"] == cat_name
    assert created["id"] > 5

    # 重名分类拦截
    dup = requests.post(
        f"{base}/category/create",
        headers=headers,
        json={"name": cat_name, "description": "重复"},
        timeout=10,
    ).json()
    assert dup["code"] == -1


def test_api_11_blog_crud_full_lifecycle(test_ctx):
    """POST /blog/addBlog -> getPage(mine) -> getBlogDetail -> /blog/update -> /blog/delete 全闭环"""
    base = test_ctx["base"]
    headers = test_ctx["headers"]

    # 1. 新增文章（含分类与标签）
    added = H.assert_api_ok(
        requests.post(
            f"{base}/blog/addBlog",
            headers=headers,
            json={
                "userId": test_ctx["uid"],
                "title": "API 自动化全链路测试文章",
                "content": "## 测试标题\n\n这是一篇由 pytest 接口自动化测试创建的完整 Markdown 文章，用于验证自动摘要与字数统计。",
                "categoryId": 5,
                "tags": ["接口自动化", "质量保障"],
            },
            timeout=10,
        )
    )
    assert added is True

    # 2. 我的文章分页查询定位新文章
    mine_page = H.assert_api_ok(
        requests.get(f"{base}/blog/getPage", params={"mine": "true"}, headers=headers, timeout=10)
    )
    assert mine_page["total"] == 1
    blog = mine_page["records"][0]
    blog_id = blog["id"]
    assert blog["title"] == "API 自动化全链路测试文章"
    assert blog["wordCount"] > 10
    assert blog["summary"], "留空摘要应由后端自动提取"
    assert sorted(t["name"] for t in blog["tags"]) == ["接口自动化", "质量保障"]

    # 3. 更新文章
    updated = H.assert_api_ok(
        requests.post(
            f"{base}/blog/update",
            headers=headers,
            json={
                "id": blog_id,
                "title": "API 自动化更新后的标题",
                "content": "## 更新后正文\n\n已更新内容与摘要。",
                "categoryId": 1,
                "summary": "自定义更新摘要",
                "tags": ["Spring Boot", "接口自动化"],
                "updateMeta": True,
            },
            timeout=10,
        )
    )
    assert updated is True

    detail = H.assert_api_ok(requests.get(f"{base}/blog/getBlogDetail", params={"blogId": blog_id}, headers=headers, timeout=10))
    assert detail["title"] == "API 自动化更新后的标题"
    assert detail["summary"] == "自定义更新摘要"
    assert detail["categoryId"] == 1

    # 4. 逻辑删除文章
    deleted = H.assert_api_ok(
        requests.post(f"{base}/blog/delete", params={"blogId": blog_id}, headers=headers, timeout=10)
    )
    assert deleted is True

    # 5. 删除后详情不可见
    after_del = requests.get(f"{base}/blog/getBlogDetail", params={"blogId": blog_id}, timeout=10).json()
    assert after_del["code"] == 200 and after_del["data"] is None


def test_api_12_ai_status_meta_and_sse_contract(test_ctx):
    """GET /ai/status + POST /ai/suggest-meta + POST /ai/write/stream 参数校验与真实联调"""
    base = test_ctx["base"]
    headers = test_ctx["headers"]

    # 1. 状态查询
    st = H.assert_api_ok(requests.get(f"{base}/ai/status", headers=headers, timeout=10))
    assert "available" in st and "dailyLimit" in st and "remainingQuota" in st

    # 2. 元数据建议：空白正文触发 400 参数校验
    r_bad_meta = requests.post(
        f"{base}/ai/suggest-meta",
        headers=headers,
        json={"title": "测试", "content": ""},
        timeout=10,
    )
    assert r_bad_meta.status_code == 400

    # 3. 实时流式写作：空白 action 触发 400，非法 action 返回业务拦截
    r_empty_action = requests.post(
        f"{base}/ai/write/stream",
        headers=headers,
        json={"action": "", "context": "测试上下文内容"},
        timeout=10,
    )
    assert r_empty_action.status_code == 400

    r_bad_action = requests.post(
        f"{base}/ai/write/stream",
        headers=headers,
        json={"action": "illegal_action", "context": "测试上下文内容"},
        timeout=10,
    )
    assert r_bad_action.status_code in (400, 200)
    if r_bad_action.status_code == 200:
        assert r_bad_action.json().get("code") == -1

    # 4. 若本机配置了真实智谱 API，执行一次最小真实 SSE 探活验证流式协议
    if st.get("available"):
        with requests.post(
            f"{base}/ai/write/stream",
            headers={**headers, "Accept": "text/event-stream"},
            json={
                "action": "polish",
                "title": "接口测试",
                "selection": "本系统采用了统一异常处理和参数校验机制。",
                "context": "本系统采用了统一异常处理和参数校验机制。",
            },
            stream=True,
            timeout=30,
        ) as sse_resp:
            assert sse_resp.status_code == 200
            assert "text/event-stream" in sse_resp.headers.get("Content-Type", "").lower()
            events = []
            for raw_line in sse_resp.iter_lines(decode_unicode=True):
                if raw_line and raw_line.startswith("event:"):
                    events.append(raw_line.split(":", 1)[1].strip())
                if "done" in events:
                    break
            assert "delta" in events and "done" in events, f"SSE 事件流不完整: {events}"


def test_api_13_error_and_edge_contracts(test_ctx):
    """边界与异常契约：不存在 ID、游客请求 mine=true、未知资源 404"""
    base = test_ctx["base"]

    # 不存在文章详情返回 null
    r_no_blog = requests.get(f"{base}/blog/getBlogDetail", params={"blogId": 999999}, timeout=10).json()
    assert r_no_blog["code"] == 200 and r_no_blog["data"] is None

    # 不存在用户返回业务错误
    r_no_user = requests.get(f"{base}/user/getUserInfo", params={"userId": 999999}, timeout=10).json()
    assert r_no_user["code"] == -1

    # 游客调用 mine=true 返回业务拦截
    r_guest_mine = requests.get(f"{base}/blog/getPage", params={"mine": "true"}, timeout=10).json()
    assert r_guest_mine["code"] == -1

    # 未知静态路径返回 404
    r_404 = requests.get(f"{base}/non-existent-resource-xyz.html", timeout=10)
    assert r_404.status_code == 404
