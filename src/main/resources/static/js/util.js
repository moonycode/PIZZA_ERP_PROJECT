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
 * ========================= */
function fetchUtil(url, action, method="GET", data=null){
    const options = { method: method, headers: {} };

    if (data instanceof FormData) {
        options.body = data;
    } else if (method !== "GET" && data !== null) {
        options.headers["Content-Type"] = "application/json";
        options.body = JSON.stringify(data);
    }

    fetch(url, options)
        .then(async res => {
            const ct = (res.headers.get("content-type") || "");
            let body = ct.includes("application/json") ? await res.json() : await res.text();

            if (!res.ok) {
                console.error("[fetchUtil] FAIL", res.status, url, body);
                return;
            }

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
 *  ✅ id 통일: #pager 기준 (혹시 남아있으면 #pagination도 같이 지원)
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
$(document).on("click", "#pager .page-link, #pagination .page-link", function () {
    const page = $(this).data("page");
    currentPage = page;
    const current = $("#pager .active a, #pagination .active a").data("page");

    if (page === "prev") { if (current > 1) loadPage(current - 1); return; }
    if (page === "next") { loadPage(current + 1); return; }
    if (!isNaN(page)) { loadPage(page); }
});

function updatePaginationUI(currentPage, totalPages, targetSelector="#pager") {
    const pag = $(targetSelector);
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
 *  로그인 페이지 가드
 *  - 로그인 상태(토큰 유효)면 /loginView로 못 들어가고 홈으로 이동
 * ========================= */
$(function(){
    if (location.pathname !== "/loginView") return;
    if (!window.Auth || !window.Auth.getToken()) return;

    fetchUtil("/api/me", function(me){
        if (!me || !me.ok) return;

        const isStore = me.role === "ROLE_STORE";
        location.href = isStore ? "/store/storeSalesMain" : "/manager/salesMain";
    });
});


/* =========================
 *  툴바 초기화 (/api/me로 역할/이름 표시)
 *  ✅ data-roles 제거하고 class 토글만 사용
 * ========================= */
$(function(){
    const $tb = $("#erp-toolbar");
    if ($tb.length === 0) return;

    $(document).off("click", "#logoutBtn").on("click", "#logoutBtn", function(){
        window.Auth.logout();
    });

    function applyRole(role){
        const isStore   = (role === "ROLE_STORE");
        const isManager = (role === "ROLE_MANAGER");
        const isAdmin   = (role === "ROLE_ADMIN");
        const isHQ      = (!isStore); // MANAGER/ADMIN

        $(".role-store-only").toggle(isStore);
        $(".role-hq-only").toggle(isHQ);
        $(".role-manager-only").toggle(isManager);
        $(".role-admin-only").toggle(isAdmin);
    }

    fetchUtil("/api/me", function(me){
        if (!me || !me.ok) return;

        const role = me.role;
        const isStore = (role === "ROLE_STORE");

        applyRole(role);

        if (isStore) {
            $("#tb-branchLabel").text("");
            $("#tb-storeName").text(me.storeName || "");
        } else {
            $("#tb-branchLabel").text("본사");
            $("#tb-storeName").text("");
        }
        $("#tb-managerName").text(me.managerName || "");

        // ✅ 링크는 id 1개씩만 두고 역할별로 href 교체
        const salesHome = isStore ? "/store/storeSalesMain" : "/manager/salesMain";
        $("#tb-logoLink").attr("href", salesHome);
        $("#tb-salesHomeLink").attr("href", salesHome);

        $("#tb-storeItemLink").attr("href", isStore ? "/store/stock/storeItem" : "/manager/stock/storeItem");
        $("#tb-storeStockLink").attr("href", isStore ? "/store/stock/storeStock" : "/manager/stock/storeStock");
        $("#tb-storeMenuLink").attr("href", isStore ? "/store/storeMenu" : "/manager/storeMenu");
    });
});
