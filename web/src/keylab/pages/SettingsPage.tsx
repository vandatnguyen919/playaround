import { useEffect, useState } from "react";
import { Link } from "react-router";
import { listBlocks, unblock, type UserRef } from "../api/people.ts";
import { toApiProblem } from "../api/problem.ts";
import Toast, { type Notice } from "../admin/Toast.tsx";
import {
  LoadMore,
  ListProblem,
  useProfileList,
} from "../profile/ProfileLists.tsx";
import "../profile/profile.css";
import "../profile/reportBlock.css";
import "./settings.css";

// Settings (AccountDesktop, AccountMobile). So far only Privacy · Blocked
// accounts (US-23): how many people I blocked, and Manage to see and unblock
// them. Sound, notifications, the other privacy rows, account, plan and the
// danger zone arrive with US-27 to US-34.

export default function SettingsPage() {
  const [managing, setManaging] = useState(false);
  const [notice, setNotice] = useState<Notice | null>(null);
  const { list, loadMore, replace } = useProfileList<UserRef>(
    "blocks",
    true,
    (token) => listBlocks({ page_size: 50, page_token: token }),
  );

  useEffect(() => {
    document.title = "Settings · KeyLab";
  }, []);

  const count =
    list.state === "ready"
      ? `${list.data.length}${list.next ? "+" : ""} blocked`
      : "…";

  const doUnblock = async (u: UserRef) => {
    try {
      await unblock(u.username);
      replace((d) => d.filter((x) => x.username !== u.username));
      setNotice({ kind: "info", title: `Unblocked @${u.username}`, body: "" });
    } catch (e) {
      setNotice({
        kind: "error",
        title: "That didn’t work",
        body: toApiProblem(e).userMessage,
      });
    }
  };

  return (
    <div className="pf st">
      <div className="st-top">
        <h1 className="h1">Settings</h1>
        <Link className="kc st-top-btn" to="/keylab/profile">
          View my profile
        </Link>
      </div>
      <div className="st-body">
        <nav aria-label="Settings sections" className="card st-nav">
          <a className="st-secl" href="#s-privacy" aria-current="true">
            <svg
              width="18"
              height="18"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2.4"
              strokeLinecap="square"
              aria-hidden="true"
            >
              <path d="M5 11h14v10H5zM8 11V7a4 4 0 0 1 8 0v4" />
            </svg>
            Privacy
          </a>
        </nav>
        <div className="st-secs">
          <section aria-labelledby="s-privacy" className="card st-sec">
            <div className="sech">
              <h2 id="s-privacy" className="h2 st-h">
                Privacy
              </h2>
            </div>
            <div className="st-row">
              <div className="st-text">
                <span className="st-label">Blocked accounts</span>
                <span className="sub">
                  People you’ve blocked can’t see your profile.
                </span>
              </div>
              <span className="mono st-value" data-testid="blocked-count">
                {count}
              </span>
              <button
                type="button"
                className="kc sm"
                onClick={() => setManaging(true)}
                data-testid="manage-blocked"
              >
                Manage
              </button>
            </div>
          </section>
        </div>
      </div>

      {managing && (
        <div
          className="pv-dialog"
          role="dialog"
          aria-modal="true"
          aria-labelledby="blocked-h"
          data-testid="blocked-dialog"
        >
          <button
            type="button"
            className="pv-dialog-back"
            aria-label="Close"
            onClick={() => setManaging(false)}
            tabIndex={-1}
          />
          <div className="card pv-dialog-body">
            <div className="pv-card-head">
              <h2 id="blocked-h" className="h2">
                Blocked accounts
              </h2>
              <button
                type="button"
                className="kc icon pv-dialog-x"
                aria-label="Close"
                onClick={() => setManaging(false)}
                autoFocus
              >
                <svg
                  width="16"
                  height="16"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="3"
                  strokeLinecap="square"
                  aria-hidden="true"
                >
                  <path d="M6 6l12 12M18 6L6 18" />
                </svg>
              </button>
            </div>
            <ListProblem list={list} />
            {list.state === "ready" && list.data.length === 0 && (
              <p className="sub">You haven’t blocked anyone.</p>
            )}
            <ul className="pv-people">
              {list.state === "ready" &&
                list.data.map((u) => (
                  <li key={u.username} className="rb-blocked">
                    <Link className="pv-col-t" to={`/keylab/u/${u.username}`}>
                      <span className="pv-col-n">
                        {u.displayName ?? u.username}
                      </span>
                      <span className="mono pv-col-s">@{u.username}</span>
                    </Link>
                    <button
                      type="button"
                      className="kc sm"
                      onClick={() => void doUnblock(u)}
                      data-testid="unblock"
                    >
                      Unblock
                    </button>
                  </li>
                ))}
            </ul>
            <LoadMore list={list} onMore={loadMore} label="Load more" />
          </div>
        </div>
      )}
      {notice && <Toast notice={notice} onDismiss={() => setNotice(null)} />}
    </div>
  );
}
