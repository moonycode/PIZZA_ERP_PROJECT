/* =========================
 *  JWT 공통(fetch 1회 래핑)
 * ========================= */
(function(){
    'use strict';

    if (window.__AUTH_FETCH_WRAPPED__) return;
    window.__AUTH_FETCH_WRAPPED__ = true;

    const TOKEN_KEY = 'ACCESS_TOKEN';

    function getToken(){ return localStorage.getItem(TOKEN_KEY); }
    function setToken(v){ localStorage.setItem(TOKEN_KEY, v); }
    function clearToken(){ localStorage.removeItem(TOKEN_KEY); }

    window.Auth = {
        TOKEN_KEY,
        getToken,
        setToken,
        clearToken,
        logout: function(){
            clearToken();
            location.href = '/loginView';
        }
    };

    const _fetch = window.fetch;
    window.fetch = function(input, init){
        init = init || {};
        init.headers = init.headers || {};

        const token = getToken();

        // Authorization이 아직 없을 때만 자동 주입
        if (token) {
            if (init.headers instanceof Headers) {
                if (!init.headers.has('Authorization')) init.headers.set('Authorization', token);
            } else {
                if (!init.headers['Authorization']) init.headers['Authorization'] = token;
            }
        }

        return _fetch(input, init).then(function(res){
            const url = (typeof input === 'string') ? input : (input && input.url) ? input.url : '';

            if (res.status === 401) {
                clearToken();
                if (location.pathname !== '/loginView' && !url.includes('/api/login')) {
                    location.href = '/loginView';
                }
            }
            if (res.status === 403) {
                if (location.pathname !== '/noPermission') {
                    location.href = '/noPermission';
                }
            }
            return res;
        });
    };
})();


/* =========================
 *  fetchUtil (JSON/텍스트 안전)
 *  - ✅ res.ok가 아니면 action을 실행하지 않아서
 *    화면 JS가 "성공 데이터"로 가정하고 터지는 문제를 막음
 * ========================= */
function fetchUtil(url, action, method="GET", data=null){
    const options = { method: method, headers: {} };

    if (data instanceof FormData) {
        options.body = data;
        // FormData는 Content-Type 자동 설정
    } else if (method !== "GET" && data !== null) {
        options.headers["Content-Type"] = "application/json";
        options.body = JSON.stringify(data);
    }

    fetch(url, options)
        .then(async res => {
            const ct = (res.headers.get("content-type") || "");
            let body;

            if (ct.includes("application/json")) body = await res.json();
            else body = await res.text();

            // ✅ 실패 응답이면 action 호출 안 함 (페이지 깨짐 방지)
            if (!res.ok) {
                console.error("[fetchUtil] FAIL", res.status, url, body);
                return;
            }

            // 기존 코드 호환: 객체/배열이면 status/ok 붙여주기
            if (body && typeof body === "object") {
                body.status = res.status;
                body.ok = res.ok;
                action(body);
                return;
            }

            action({ status: res.status, ok: res.ok, body: body });
        })
        .catch(err => console.error("[fetchUtil] ERROR", url, err));
}


/* =========================
 *  공통 Alert/유틸/페이지네이션
 * ========================= */
function showAlert(message, onConfirm, modal) {
    let modalId = "#alertModal";
    if(modal === "check") modalId = "#alertModalConfirm";

    $(modalId).find(".alertMessage").text(message);
    $(modalId).find(".alert-confirm-btn").off("click").on("click", function () {
        if (typeof onConfirm === "function") onConfirm();
        $(modalId).modal("hide");
    });
    $(modalId).modal("show");
}

function isEmpty(value) { return !value || value.trim() === ""; }

let currentPage = 1;
$(document).on("click", "#pagination .page-link", function () {
    const page = $(this).data("page");
    currentPage = page;
    const current = $("#pagination .active a").data("page");

    if (page === "prev") { if (current > 1) loadPage(current - 1); return; }
    if (page === "next") { loadPage(current + 1); return; }
    if (!isNaN(page)) { loadPage(page); }
});

function updatePaginationUI(currentPage, totalPages) {
    const pag = $("#pagination");
    pag.empty();

    const blockSize = 5;
    const currentBlock = Math.floor((currentPage - 1) / blockSize);
    const startPage = currentBlock * blockSize + 1;
    const endPage = Math.min(startPage + blockSize - 1, totalPages);

    pag.append(`
        <li class="page-item ${currentPage === 1 ? "disabled" : ""}">
            <a class="page-link" data-page="prev">이전</a>
        </li>
    `);

    for (let i = startPage; i <= endPage; i++) {
        pag.append(`
            <li class="page-item ${i === currentPage ? "active" : ""}">
                <a class="page-link" data-page="${i}">${i}</a>
            </li>
        `);
    }

    pag.append(`
        <li class="page-item ${currentPage === totalPages ? "disabled" : ""}">
            <a class="page-link" data-page="next">다음</a>
        </li>
    `);
}


/* =========================
 *  툴바 초기화 (/api/me로 역할/이름 표시)
 * ========================= */
$(function(){
    const $tb = $("#erp-toolbar");
    if ($tb.length === 0) return;

    $(document).off("click", "#logoutBtn").on("click", "#logoutBtn", function(){
        window.Auth.logout();
    });

    function applyRole(role){
        $("[data-roles]").each(function(){
            const roles = (($(this).attr("data-roles") || "")).split(",").map(s => s.trim());
            if (roles.includes(role)) $(this).show();
            else $(this).hide();
        });

        $(".dropdown-menu a[data-roles]").each(function(){
            const roles = (($(this).attr("data-roles") || "")).split(",").map(s => s.trim());
            if (roles.includes(role)) $(this).show();
            else $(this).hide();
        });

        $(".dropdown-menu a:not([data-roles])").show();
    }

    fetchUtil("/api/me", function(me){
        if (!me || !me.ok) return;

        const role = me.role;

        applyRole(role);

        if (role === "ROLE_STORE") {
            $("#tb-branchLabel").text("");
            $("#tb-storeName").text(me.storeName || "");
        } else {
            $("#tb-branchLabel").text("본사");
            $("#tb-storeName").text("");
        }
        $("#tb-managerName").text(me.managerName || "");

        if (role === "ROLE_STORE") {
            $("#tb-logoLink").attr("href", "/store/storeSalesMain");
            $("#tb-salesHomeLink").attr("href", "/store/storeSalesMain");
        } else {
            $("#tb-logoLink").attr("href", "/manager/salesMain");
            $("#tb-salesHomeLink").attr("href", "/manager/salesMain");
        }
    });
});
