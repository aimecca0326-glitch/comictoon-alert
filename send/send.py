# -*- coding: utf-8 -*-
"""
코믹툰 알림 보내기 — PC 에서 폰의 「코믹툰 알림」 앱으로 푸시를 보낸다.

  창으로 쓰기:   pythonw send.py
  명령으로 쓰기: python send.py "제목" "내용" [--urgent] [--link https://...]

다른 프로그램에서 쓰기:
  import send
  send.보내기("새 주문", "코믹툰 2건 35,000원", 중요=False, 링크="")

열쇠 파일(service-account.json)은 저장소 밖 C:\\Users\\comic\\alert-app-keys\\ 에만 둔다.
"""
import json
import sys

KEY_FILE = r"C:\Users\comic\alert-app-keys\service-account.json"
TOPIC = "all"   # 앱이 구독하는 주제

_creds = None


def _token():
    """열쇠 파일로 구글에 로그인해 1시간짜리 출입증을 받는다 (만료되면 다시 받음)"""
    global _creds
    from google.oauth2 import service_account
    from google.auth.transport.requests import Request
    if _creds is None:
        _creds = service_account.Credentials.from_service_account_file(
            KEY_FILE, scopes=["https://www.googleapis.com/auth/firebase.messaging"])
    if not _creds.valid:
        _creds.refresh(Request())
    return _creds.token


def 보내기(제목, 내용="", 중요=False, 링크=""):
    """폰으로 알림 한 건 보내기. 성공하면 True"""
    import requests
    project = json.load(open(KEY_FILE, encoding="utf-8"))["project_id"]
    body = {
        "message": {
            "topic": TOPIC,
            # notification 칸 없이 data 로만 보낸다 → 앱이 꺼져 있어도 앱 코드가 받아서
            # 목록에 쌓고 종류별 소리를 낸다
            "data": {
                "title": str(제목),
                "body": str(내용),
                "level": "urgent" if 중요 else "normal",
                "link": str(링크 or ""),
            },
            "android": {"priority": "high", "ttl": "86400s"},
        }
    }
    r = requests.post(
        f"https://fcm.googleapis.com/v1/projects/{project}/messages:send",
        headers={"Authorization": "Bearer " + _token(),
                 "Content-Type": "application/json; charset=utf-8"},
        data=json.dumps(body, ensure_ascii=False).encode("utf-8"),
        timeout=20,
    )
    if r.status_code != 200:
        raise RuntimeError(f"보내기 실패 {r.status_code}: {r.text[:300]}")
    return True


# ---------------- 창 ----------------

def 창():
    import tkinter as tk
    from tkinter import messagebox

    BG, PANEL, FG, DIM, ACC, RED = "#0b1220", "#141d2f", "#eaf0fb", "#93a3bd", "#fbbf24", "#f87171"
    w = tk.Tk()
    w.title("코믹툰 알림 보내기")
    w.configure(bg=BG)
    w.geometry("440x420")
    F = ("Malgun Gothic", 11)

    def label(t):
        tk.Label(w, text=t, bg=BG, fg=DIM, font=("Malgun Gothic", 10), anchor="w").pack(fill="x", padx=18, pady=(12, 2))

    label("제목")
    e_title = tk.Entry(w, font=("Malgun Gothic", 13), bg=PANEL, fg=FG, insertbackground=FG, relief="flat")
    e_title.pack(fill="x", padx=18, ipady=6)

    label("내용")
    t_body = tk.Text(w, font=F, bg=PANEL, fg=FG, insertbackground=FG, relief="flat", height=5, wrap="word")
    t_body.pack(fill="x", padx=18)

    label("링크 (없으면 비워 두기)")
    e_link = tk.Entry(w, font=F, bg=PANEL, fg=FG, insertbackground=FG, relief="flat")
    e_link.pack(fill="x", padx=18, ipady=4)

    v_urgent = tk.BooleanVar(value=False)
    tk.Checkbutton(w, text="  중요 (알람 소리로 크게)", variable=v_urgent, bg=BG, fg=RED,
                   selectcolor=PANEL, activebackground=BG, activeforeground=RED,
                   font=F).pack(anchor="w", padx=14, pady=(12, 0))

    status = tk.Label(w, text="", bg=BG, fg=DIM, font=("Malgun Gothic", 10))

    def go(_=None):
        title = e_title.get().strip()
        if not title:
            messagebox.showinfo("코믹툰 알림", "제목을 써 주세요")
            return
        status.config(text="보내는 중…", fg=DIM); w.update()
        try:
            보내기(title, t_body.get("1.0", "end").strip(), v_urgent.get(), e_link.get().strip())
            status.config(text="보냈습니다 ✓", fg=ACC)
            e_title.delete(0, "end"); t_body.delete("1.0", "end"); e_link.delete(0, "end")
            v_urgent.set(False)
        except Exception as ex:
            status.config(text="실패: " + str(ex)[:60], fg=RED)

    tk.Button(w, text="보내기", command=go, bg=ACC, fg="#1a1300", font=("Malgun Gothic", 13, "bold"),
              relief="flat", activebackground=ACC).pack(fill="x", padx=18, pady=(14, 4), ipady=6)
    status.pack()
    e_title.bind("<Return>", go)
    e_title.focus()
    w.mainloop()


if __name__ == "__main__":
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    if not args:
        창()
    else:
        urgent = "--urgent" in sys.argv
        link = ""
        if "--link" in sys.argv:
            i = sys.argv.index("--link")
            link = sys.argv[i + 1] if i + 1 < len(sys.argv) else ""
            args = [a for a in args if a != link]
        보내기(args[0], args[1] if len(args) > 1 else "", urgent, link)
        print("보냈습니다")
