'use strict';
const $ = (s, root = document) => root.querySelector(s);
const $$ = (s, root = document) => [...root.querySelectorAll(s)];
const icon = (name, cls = '') => `<svg class="icon ${cls}" aria-hidden="true"><use href="#i-${name}"/></svg>`;
const escapeHtml = value => String(value ?? '').replace(/[&<>"']/g, ch => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[ch]));
const money = amount => new Intl.NumberFormat('vi-VN').format(amount) + ' ₫';
const categories = [ ['all', 'Tất cả', 'grid'], ['electronics', 'Đồ điện tử', 'electronics'], ['furniture', 'Nội thất', 'furniture'], ['books', 'Sách & truyện', 'books'], ['fashion', 'Thời trang', 'fashion'], ['home', 'Đồ gia dụng', 'home'], ['sports', 'Thể thao', 'sports'] ];
const locations = ['TP. Hồ Chí Minh', 'Hà Nội', 'Đà Nẵng', 'Hải Phòng', 'Cần Thơ', 'Bình Dương', 'Đồng Nai', 'Khác'];
const categoryName = id => categories.find(c => c[0] === id)?.[1] || 'Khác';
const fallbackPhotos = { 'photo-1516035069371-29a1b244cc32': 'camera', 'photo-1567538096630-e0c55bd6374c': 'chair', 'photo-1546435770-a3e426bf472b': 'headphones', 'photo-1544947950-fa07a98d237f': 'books', 'photo-1507473885765-e6ed057f782c': 'lamp', 'photo-1525966222134-fcfa99b8ae77': 'shoes', 'photo-1485965120184-e220f721d03e': 'bicycle', 'photo-1501004318641-b39e6451bec6': 'plant', 'photo-1587829741301-dc798b83add3': 'keyboard', 'photo-1553062407-98eeb64c6a62': 'backpack', 'photo-1514228742587-6b1558fcca3d': 'ceramics', 'photo-1491841550275-ad7854e35ca6': 'books' };
function fallbackImage(img) { if (img.dataset.failed) return; const match = Object.entries(fallbackPhotos).find(([photo]) => img.src.includes(photo)); const name = match?.[1] || ({ electronics: 'camera', furniture: 'chair', books: 'books', fashion: 'backpack', home: 'plant', sports: 'bicycle' })[img.dataset.fallback]; img.dataset.failed = 'true'; img.src = name ? `/assets/products/${name}.svg` : '/assets/placeholder.svg'; }
const statuses = { pending: 'Chờ duyệt', approved: 'Đang hiển thị', rejected: 'Bị từ chối', sold: 'Đã giao dịch' };
const state = { user: null, demo: false, listings: [], favorites: new Set(), view: 'home', category: 'all', location: '', min: '', max: '', condition: false, exchange: false, query: '', sort: 'newest', limit: 8, mine: [], conversations: [], conversationId: null, admin: null, adminTab: 'pending', images: [], rating: 5, authNext: null, lastMessages: '', dialogGeneration: 0 };
let toastTimer, refreshBusy = false, viewGeneration = 0;
const modal = $('#modal');

async function api(path, data) {
  const response = await fetch('/api/' + path, { method: data === undefined ? 'GET' : 'POST', credentials: 'same-origin', headers: data === undefined ? {} : { 'Content-Type': 'application/json' }, body: data === undefined ? undefined : JSON.stringify(data) });
  let result;
  try { result = await response.json(); } catch { throw new Error('Máy chủ trả về dữ liệu không hợp lệ. Vui lòng thử lại.'); }
  if (!response.ok) { const error = new Error(result.error || 'Không thể kết nối đến máy chủ'); error.status = response.status; throw error; }
  return result;
}
function toast(message, error = false) { clearTimeout(toastTimer); $('#toast').textContent = message; $('#toast').classList.toggle('error', error); $('#toast').hidden = false; toastTimer = setTimeout(() => { $('#toast').hidden = true; }, 4800); }
function showModal(html, size = '') { state.dialogGeneration++; modal.className = size; $('#modal-content').innerHTML = html; if (!modal.open) modal.showModal(); }
function closeModal() { state.dialogGeneration++; modal.close(); }
function requireAuth(next) { if (state.user) return true; state.authNext = next; showAuth(); return false; }
function initials(name) { return escapeHtml(name.split(' ').filter(Boolean).slice(-2).map(s => s[0]).join('')); }
function avatar(user, large = false) { return `<span class="avatar ${large ? 'large' : ''}">${initials(user.name)}</span>`; }
function timeAgo(iso) { const minutes = Math.max(1, Math.floor((Date.now() - Date.parse(iso)) / 60000)); return minutes < 60 ? `${minutes} phút trước` : minutes < 1440 ? `${Math.floor(minutes / 60)} giờ trước` : `${Math.floor(minutes / 1440)} ngày trước`; }
function imageSrc(listing) { return escapeHtml(listing.images?.[0] || '/assets/placeholder.svg'); }
function priceLabel(listing) { return listing.mode === 'exchange' ? 'Ưu tiên trao đổi' : money(listing.price); }
function statusBadge(status) { return `<span class="status-badge status-${escapeHtml(status)}">${statuses[status] || escapeHtml(status)}</span>`; }
function empty(title, message, action = '', symbol = 'search') { return `<div class="empty-state">${icon(symbol)}<h3>${title}</h3><p>${message}</p>${action}</div>`; }
function formError(form, message) { let el = $('.form-error', form); if (!el) { el = document.createElement('div'); el.className = 'form-error'; el.setAttribute('role', 'alert'); form.prepend(el); } el.textContent = message; el.scrollIntoView({ block: 'nearest' }); }
function loading() { return '<div class="loading" role="status">Đang tải dữ liệu…</div>'; }
function updateHeader() {
  $('#account-button').innerHTML = state.user ? `${avatar(state.user)}<span>${escapeHtml(state.user.name.split(' ').slice(-2).join(' '))}</span>` : `${icon('user')}<span>Đăng nhập</span>`;
  $('#admin-nav').hidden = state.user?.role !== 'admin';
  $('#favorite-count').textContent = state.favorites.size;
  $('#favorite-count').hidden = !state.favorites.size;
  $('#demo-label').textContent = state.demo ? 'Bản trải nghiệm · Sản phẩm minh hoạ' : 'Kết nối trực tiếp người mua & người bán';
  $$('.nav-links [data-view]').forEach(b => b.classList.toggle('active', b.dataset.view === state.view));
  $('#nav-location').textContent = state.location || 'Toàn quốc';
}
async function refreshListings() { state.listings = (await api('listings')).listings; }
async function refreshFavorites() { state.favorites = state.user ? new Set((await api('favorites')).ids) : new Set(); updateHeader(); }
function renderFilters() {
  $('#categories').innerHTML = categories.map(([id, name, symbol]) => `<button class="category ${state.category === id ? 'active' : ''}" data-category="${id}" aria-pressed="${state.category === id}">${icon(symbol)}<span>${name}</span></button>`).join('');
  $('#category-filters').innerHTML = categories.map(([id, name]) => `<label class="radio-row"><input type="radio" name="category" value="${id}" ${state.category === id ? 'checked' : ''}>${name}<span class="count">${state.listings.filter(l => id === 'all' || l.category === id).length}</span></label>`).join('');
  $('#location-filter').innerHTML = `<option value="">Toàn quốc</option>` + locations.map(l => `<option ${state.location === l ? 'selected' : ''}>${escapeHtml(l)}</option>`).join('');
  $('#price-min').value = state.min; $('#price-max').value = state.max;
  $('#condition-filter').checked = state.condition; $('#exchange-filter').checked = state.exchange;
}
function productCard(l, owned = false) {
  const saved = state.favorites.has(l.id);
  return `<article class="product-card"><button class="product-image" data-product="${escapeHtml(l.id)}" aria-label="Xem ${escapeHtml(l.title)}"><img src="${imageSrc(l)}" alt="${escapeHtml(l.title)}" loading="lazy" data-fallback="${escapeHtml(l.category)}"><span class="product-badge ${l.mode !== 'sell' ? 'exchange' : ''}">${l.mode !== 'sell' ? icon('exchange') + 'Có thể trao đổi' : 'Mới ' + l.condition + '%'}</span></button><button class="heart-button ${saved ? 'saved' : ''}" data-favorite="${escapeHtml(l.id)}" aria-pressed="${saved}" aria-label="${saved ? 'Bỏ lưu' : 'Lưu'} ${escapeHtml(l.title)}">${icon('heart')}</button><div class="product-info"><div class="product-category">${categoryName(l.category)} · ${l.condition}% mới</div><button class="product-title" data-product="${escapeHtml(l.id)}">${escapeHtml(l.title)}</button><div class="price ${l.mode === 'exchange' ? 'exchange-price' : ''}">${priceLabel(l)}</div><div class="product-meta"><span>${icon('pin')}${escapeHtml(l.location)}</span><span>${timeAgo(l.created)}</span></div><div class="product-seller">${avatar(l.seller)}<span>${escapeHtml(l.seller.name)}</span><span class="seller-check">${icon(l.seller.reviewCount ? 'star' : 'shield')}${l.seller.reviewCount ? l.seller.rating.toFixed(1) : 'Đã xác thực'}</span></div>${owned ? `<div class="own-actions">${statusBadge(l.status)}${l.status === 'approved' ? `<br><button data-sold="${escapeHtml(l.id)}">Đánh dấu đã giao dịch</button>` : ''}${l.reason ? `<p>${escapeHtml(l.reason)}</p>` : ''}</div>` : ''}</div></article>`;
}
function renderProducts() {
  let list = state.listings.filter(l => (state.category === 'all' || l.category === state.category) && (!state.location || l.location === state.location) && (state.min === '' || l.price >= Number(state.min)) && (state.max === '' || l.price <= Number(state.max)) && (!state.condition || l.condition >= 95) && (!(state.exchange || state.view === 'exchange') || l.mode !== 'sell') && (state.view !== 'favorites' || state.favorites.has(l.id)));
  if (state.query) { const normalize = v => v.normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd').toLowerCase(); const q = normalize(state.query); list = list.filter(l => normalize(l.title + ' ' + l.description + ' ' + categoryName(l.category)).includes(q)); }
  if (state.sort === 'price-asc') list.sort((a, b) => a.price - b.price);
  if (state.sort === 'price-desc') list.sort((a, b) => b.price - a.price);
  if (state.sort === 'condition') list.sort((a, b) => b.condition - a.condition);
  $('#listing-heading').textContent = state.view === 'exchange' ? 'Mình đổi đồ nhé' : state.view === 'favorites' ? 'Những món đồ đã lưu' : state.query ? `Kết quả tìm kiếm` : state.category !== 'all' ? categoryName(state.category) : 'Mới lên kệ';
  $('#section-eyebrow').textContent = state.view === 'exchange' ? 'ĐỔI ĐỒ, THÊM NIỀM VUI' : state.view === 'favorites' ? 'GÓC ĐỒ BẠN THÍCH' : 'GÓC ĐỒ HAY';
  $('#result-count').textContent = `${list.length} món đồ đang chờ một người chủ mới${state.demo ? ' · Dữ liệu trải nghiệm' : ''}`;
  $('#listing-grid').innerHTML = list.length ? list.slice(0, state.limit).map(l => productCard(l)).join('') : empty('Chưa tìm thấy món đồ phù hợp', state.view === 'favorites' ? 'Nhấn vào trái tim trên sản phẩm để lưu lại những món đồ bạn thích.' : 'Thử thay đổi từ khóa, khu vực hoặc khoảng giá để khám phá thêm nhé.', `<button class="button outline" data-action="reset">${state.view === 'favorites' ? 'Khám phá sản phẩm' : 'Xóa bộ lọc'}</button>`);
  $('#load-more-area').innerHTML = list.length > state.limit ? `<button class="button outline" data-action="load-more">Xem thêm sản phẩm ${icon('down')}</button><p class="input-hint">Đang hiển thị ${Math.min(state.limit, list.length)} / ${list.length} sản phẩm</p>` : '';
  const chips = [];
  if (state.query) chips.push(['query', 'Tìm: ' + state.query]);
  if (state.category !== 'all') chips.push(['category', categoryName(state.category)]);
  if (state.location) chips.push(['location', state.location]);
  if (state.min !== '' || state.max !== '') chips.push(['price', `${money(state.min || 0)} – ${state.max === '' ? 'không giới hạn' : money(state.max)}`]);
  if (state.condition) chips.push(['condition', 'Mới từ 95%']);
  if (state.exchange) chips.push(['exchange', 'Có thể trao đổi']);
  $('#active-filters').innerHTML = chips.map(([key, label]) => `<button class="chip" data-remove-filter="${key}" aria-label="Bỏ bộ lọc ${escapeHtml(label)}">${escapeHtml(label)}${icon('close')}</button>`).join('');
  updateHeader();
}
function refreshMarket() { state.limit = 8; renderFilters(); renderProducts(); }
async function setView(view, scroll = true) {
  if (['favorites', 'mine', 'messages', 'admin'].includes(view) && !requireAuth(() => setView(view))) return;
  if (view === 'admin' && state.user?.role !== 'admin') { toast('Khu vực này dành cho quản trị viên.', true); return; }
  const generation = ++viewGeneration; state.view = view; history.replaceState(null, '', '#' + view);
  $('#home-content').hidden = view !== 'home'; const market = ['home', 'exchange', 'favorites'].includes(view);
  $('#marketplace').hidden = !market; $('#workspace').hidden = market; $('#community-banner').hidden = !market;
  updateHeader();
  if (market) { renderFilters(); renderProducts(); }
  else {
    $('#workspace').innerHTML = loading();
    try {
      if (view === 'mine') { state.mine = (await api('mine')).listings; if (generation === viewGeneration) renderMine(); }
      if (view === 'messages') { state.conversations = (await api('conversations')).conversations; if (generation === viewGeneration) { if (!state.conversations.some(c => c.id === state.conversationId)) { const preferred = state.user.id === 'demo' ? 'demo-chat-minh' : 'demo-chat-' + state.user.id; state.conversationId = (state.conversations.find(c => c.id === preferred) || state.conversations.at(-1))?.id || null; } renderConversations(); if (state.conversationId) await openConversation(state.conversationId); } }
      if (view === 'admin') { state.admin = await api('admin'); if (generation === viewGeneration) renderAdmin(); }
    } catch (e) { if (generation === viewGeneration) $('#workspace').innerHTML = empty('Chưa tải được dữ liệu', escapeHtml(e.message), `<button class="button outline" data-view="${view}">Thử lại</button>`); }
  }
  if (scroll) window.scrollTo({ top: 0, behavior: 'smooth' });
}
function resetFilters() { Object.assign(state, { category: 'all', location: '', min: '', max: '', condition: false, exchange: false, query: '', limit: 8 }); $('#search').value = ''; if (state.view === 'favorites') setView('home'); else refreshMarket(); }
async function toggleFavorite(id) { if (!requireAuth(() => toggleFavorite(id))) return; const result = await api('favorites/' + id, {}); result.saved ? state.favorites.add(id) : state.favorites.delete(id); updateHeader(); if (['home', 'exchange', 'favorites'].includes(state.view)) renderProducts(); $$(`[data-favorite="${CSS.escape(id)}"]`).forEach(b => { b.classList.toggle('saved', result.saved); b.setAttribute('aria-pressed', result.saved); }); toast(result.saved ? 'Đã lưu món đồ vào danh sách yêu thích.' : 'Đã bỏ lưu sản phẩm.'); }

function showAuth(register = false) {
  showModal(`<div class="auth-logo brand"><span class="brand-mark">v<span>↗</span></span>vòng mới.</div><h2 id="modal-title">${register ? 'Bắt đầu một vòng mới' : 'Chào bạn, lại là Vòng Mới!'}</h2><p class="dialog-subtitle">${register ? 'Tạo tài khoản để mua, bán và trao đổi đồ cũ.' : 'Đăng nhập để tìm món đồ và kết nối với nhau.'}</p><form id="auth-form" data-mode="${register ? 'register' : 'login'}"><div class="form-error" role="alert"></div>${register ? '<div class="form-field"><label for="auth-name">Tên của bạn</label><input id="auth-name" name="name" required minlength="2" maxlength="60" autocomplete="name" placeholder="Ví dụ: Minh Anh"></div>' : ''}<div class="form-field"><label for="auth-email">Email</label><input id="auth-email" name="email" type="email" required maxlength="254" autocomplete="email" placeholder="ban@email.com"></div><div class="form-field"><label for="auth-password">Mật khẩu</label><input id="auth-password" name="password" type="password" required minlength="${register ? 8 : 1}" maxlength="128" autocomplete="${register ? 'new-password' : 'current-password'}" placeholder="${register ? 'Ít nhất 8 ký tự' : 'Nhập mật khẩu của bạn'}"></div>${register ? '<p class="form-note">Một mã xác thực sẽ được gửi tới email của bạn.</p>' : ''}<button class="button primary full" type="submit">${register ? 'Tạo tài khoản' : 'Đăng nhập'} ${icon('arrow')}</button></form><p class="form-footer">${register ? 'Đã có tài khoản? <button data-action="login">Đăng nhập</button>' : 'Chưa có tài khoản? <button data-action="register">Đăng ký miễn phí</button>'}</p>${!register ? '<p class="form-footer"><button data-action="verify-existing">Xác thực email / Gửi lại mã</button></p>' : ''}${state.demo && !register ? `<div class="demo-box"><p>Chế độ trải nghiệm — chọn vai trò để khám phá:</p><div class="demo-buttons"><button data-demo="demo">Người mua</button><button data-demo="minh">Minh Anh</button><button data-demo="linh">Linh Nguyễn</button><button data-demo="nam">Hoàng Nam</button><button data-demo="admin">Quản trị viên</button></div></div>` : ''}`);
}
function showVerify(email = '', code = '') {
  showModal(`<div class="modal-eyebrow">CHỈ CÒN MỘT BƯỚC</div><h2 id="modal-title">Xác thực email</h2><p class="dialog-subtitle">Nhập mã 6 chữ số được gửi tới email. Mã có hiệu lực 15 phút.</p>${code ? `<div class="notice warning">Chế độ phát triển: chưa kết nối dịch vụ email. Dùng mã thử nghiệm bên dưới.<strong class="verification-code">${escapeHtml(code)}</strong></div>` : ''}<form id="verify-form"><div class="form-error" role="alert"></div><div class="form-field"><label for="verify-email">Email</label><input id="verify-email" type="email" name="email" value="${escapeHtml(email)}" required autocomplete="email"></div><div class="form-field"><label for="verify-code">Mã xác thực</label><input id="verify-code" name="code" type="text" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" required placeholder="000000" autocomplete="one-time-code"></div><button class="button primary full" type="submit">Xác thực & đăng nhập ${icon('check')}</button><p class="form-footer">Chưa nhận được mã? <button type="button" data-action="resend">Gửi lại mã</button></p></form>`);
}
async function afterLogin(user) { state.user = user; await refreshFavorites(); closeModal(); toast('Chào ' + user.name + '!'); const next = state.authNext; state.authNext = null; if (next) await next(); else await setView(state.view === 'admin' && user.role !== 'admin' ? 'home' : state.view, false); }
function showAccount() {
  if (!state.user) { state.authNext = null; showAuth(); return; }
  showModal(`<h2 id="modal-title">Tài khoản của bạn</h2><div class="user-summary">${avatar(state.user, true)}<div><h3>${escapeHtml(state.user.name)}</h3><p>${state.user.role === 'admin' ? 'Quản trị viên' : 'Thành viên'} · Email đã xác thực</p></div></div><div class="account-menu"><button data-menu-view="mine">${icon('bag')} Quản lý tin đăng</button><button data-menu-view="favorites">${icon('heart')} Đồ yêu thích (${state.favorites.size})</button><button data-menu-view="messages">${icon('chat')} Tin nhắn & giao dịch</button>${state.user.role === 'admin' ? `<button data-menu-view="admin">${icon('shield')} Trang quản trị</button>` : ''}<button data-action="logout">${icon('logout')} Đăng xuất</button></div>${state.demo ? '<p class="form-note">Bản trải nghiệm. Bạn có thể đăng xuất để thử một vai trò khác.</p>' : ''}`);
}
async function showProduct(id) {
  showModal(loading(), 'wide'); const generation = state.dialogGeneration;
  try {
    const { listing: l, reviews } = await api('listings/' + id); if (generation !== state.dialogGeneration || !modal.open) return;
    state.product = l; const mine = l.sellerId === state.user?.id; const available = l.status === 'approved';
    showModal(`<div class="detail-grid"><div><div class="detail-photo"><img id="detail-main-image" src="${imageSrc(l)}" alt="${escapeHtml(l.title)}" data-fallback="${escapeHtml(l.category)}"></div><div class="detail-thumbs">${l.images.map((src, i) => `<button class="${i === 0 ? 'active' : ''}" data-thumbnail="${i}" aria-label="Xem ảnh ${i + 1}"><img src="${escapeHtml(src)}" alt="Ảnh ${i + 1}" data-fallback="${escapeHtml(l.category)}"></button>`).join('')}</div></div><div class="detail-content"><div class="detail-category">${categoryName(l.category)} · ${escapeHtml(l.location)}</div><h2 id="modal-title">${escapeHtml(l.title)}</h2><div class="price">${priceLabel(l)}</div><div class="detail-tags"><span>Độ mới ${l.condition}%</span>${l.mode !== 'sell' ? '<span>Có thể trao đổi</span>' : ''}<span>${statuses[l.status]}</span></div><p class="detail-description">${escapeHtml(l.description)}</p><div class="seller-box">${avatar(l.seller, true)}<div><strong>${escapeHtml(l.seller.name)}</strong><small>${l.seller.reviewCount ? '★ ' + l.seller.rating + ' · ' + l.seller.reviewCount + ' đánh giá' : 'Chưa có đánh giá'} · Email đã xác thực</small></div></div>${!mine && available ? `<div class="detail-actions"><button class="button primary" data-chat-listing="${escapeHtml(l.id)}">${icon('chat')} Nhắn người bán</button><button class="icon-button heart-button-detail ${state.favorites.has(l.id) ? 'saved' : ''}" data-favorite="${escapeHtml(l.id)}" aria-label="Lưu sản phẩm">${icon('heart')}</button></div>${l.mode !== 'sell' ? `<button class="button outline full" data-exchange-listing="${escapeHtml(l.id)}">${icon('exchange')} Đề nghị trao đổi</button>` : ''}` : `<div class="notice">${mine ? 'Đây là tin đăng của bạn. Quản lý giao dịch trong mục Tin nhắn.' : 'Sản phẩm hiện không còn sẵn sàng giao dịch.'}</div>`}<div class="detail-report">Hẹn gặp và kiểm tra sản phẩm trước khi thanh toán.${available && !mine ? `<br><button data-report-listing="${escapeHtml(l.id)}">Báo cáo tin đăng này</button>` : ''}</div></div></div><div class="review-section"><h3>Đánh giá người bán <span class="muted">(${reviews.length})</span></h3>${reviews.length ? reviews.map(r => `<div class="review-item">${avatar(r.buyer)}<div><strong>${escapeHtml(r.buyer.name)}</strong> <span class="stars">${'★'.repeat(r.rating)}${'☆'.repeat(5 - r.rating)}</span><p>${escapeHtml(r.comment)}</p></div></div>`).join('') : '<p class="review-empty">Chưa có đánh giá. Chỉ người mua đã hoàn tất giao dịch mới được đánh giá.</p>'}</div>`, 'wide');
  } catch (e) { if (generation === state.dialogGeneration) { closeModal(); toast(e.message, true); } }
}
function showPost() {
  if (!requireAuth(showPost)) return; state.images = [];
  showModal(`<div class="modal-eyebrow">MỘT MÓN ĐỒ, MỘT CƠ HỘI MỚI</div><h2 id="modal-title">Đăng tin miễn phí</h2><p class="dialog-subtitle">Mô tả rõ ràng, ảnh chân thực — kết nối dễ dàng hơn.</p><form id="post-form"><div class="form-error" role="alert"></div><span class="field-label">Ảnh sản phẩm <span class="muted">(1–4 ảnh)</span></span><label class="upload-zone" for="product-images">${icon('upload')}<span>Chọn ảnh thực tế của sản phẩm<small>JPG, PNG, WebP · Tối đa 8 MB/ảnh trước khi tối ưu</small></span></label><input class="sr-only" id="product-images" type="file" accept="image/jpeg,image/png,image/webp" multiple><div class="image-previews" id="image-previews"></div><div class="form-field"><label for="post-title">Tiêu đề tin đăng *</label><input id="post-title" name="title" required minlength="5" maxlength="120" placeholder="Ví dụ: Ghế gỗ sồi còn mới, cần tìm chủ mới"></div><div class="form-row"><div class="form-field"><label for="post-category">Danh mục *</label><select id="post-category" name="category">${categories.slice(1).map(([id, name]) => `<option value="${id}">${name}</option>`).join('')}</select></div><div class="form-field"><label for="post-mode">Bạn muốn *</label><select id="post-mode" name="mode"><option value="sell">Bán sản phẩm</option><option value="both">Bán hoặc trao đổi</option><option value="exchange">Chỉ trao đổi</option></select></div></div><div class="form-row"><div class="form-field"><label for="post-price">Giá bán / Giá trị tham khảo (VNĐ) *</label><input id="post-price" type="number" name="price" min="1000" max="10000000000" step="1000" required placeholder="Ví dụ: 350000"></div><div class="form-field"><label for="post-condition">Độ mới (%) *</label><input id="post-condition" type="number" name="condition" min="1" max="100" value="90" required><small>Ước lượng theo tình trạng thực tế</small></div></div><div class="form-field"><label for="post-location">Khu vực giao dịch *</label><select id="post-location" name="location">${locations.map(l => `<option>${escapeHtml(l)}</option>`).join('')}</select></div><div class="form-field"><label for="post-description">Mô tả sản phẩm *</label><textarea id="post-description" name="description" minlength="20" maxlength="4000" required rows="4" placeholder="Thời gian đã sử dụng, tình trạng, khuyết điểm (nếu có), phụ kiện đi kèm và món đồ muốn trao đổi…"></textarea></div><div class="notice">Tin đăng sẽ được quản trị viên kiểm duyệt trước khi hiển thị. Không đăng hàng cấm, hàng giả hoặc nội dung gây hiểu nhầm.</div><button class="button primary full" type="submit">Gửi tin chờ duyệt ${icon('arrow')}</button></form>`, 'medium');
}
async function optimizeImage(file) {
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) throw new Error('Vui lòng chọn ảnh JPG, PNG hoặc WebP.');
  if (file.size > 8 * 1024 * 1024) throw new Error('Mỗi ảnh gốc không được vượt quá 8 MB.');
  const src = await new Promise((resolve, reject) => { const reader = new FileReader(); reader.onload = () => resolve(reader.result); reader.onerror = () => reject(new Error('Không đọc được ảnh.')); reader.readAsDataURL(file); });
  const image = await new Promise((resolve, reject) => { const img = new Image(); img.onload = () => resolve(img); img.onerror = () => reject(new Error('Tệp ảnh bị lỗi.')); img.src = src; });
  if (image.width * image.height > 40000000) throw new Error('Ảnh có độ phân giải quá lớn. Vui lòng chọn ảnh dưới 40 megapixel.');
  const scale = Math.min(1, 1280 / Math.max(image.width, image.height)); const canvas = document.createElement('canvas'); canvas.width = Math.max(1, Math.round(image.width * scale)); canvas.height = Math.max(1, Math.round(image.height * scale));
  const ctx = canvas.getContext('2d'); ctx.fillStyle = '#fff'; ctx.fillRect(0, 0, canvas.width, canvas.height); ctx.drawImage(image, 0, 0, canvas.width, canvas.height);
  let output = canvas.toDataURL('image/jpeg', .85); if (output.length > 1300000) output = canvas.toDataURL('image/jpeg', .6); if (output.length > 1300000) throw new Error('Ảnh vẫn quá lớn sau khi tối ưu. Vui lòng chọn ảnh nhỏ hơn.'); return output;
}
function renderImagePreviews() { $('#image-previews').innerHTML = state.images.map((src, i) => `<div class="image-preview"><img src="${src}" alt="Ảnh tải lên ${i + 1}"><button type="button" data-remove-image="${i}" aria-label="Xóa ảnh ${i + 1}">${icon('close')}</button></div>`).join(''); }
function renderMine() { $('#workspace').innerHTML = `<div class="workspace-title"><div><span class="eyebrow">GÓC ĐỒ CỦA BẠN</span><h1>Tin đăng của tôi</h1><p>Theo dõi trạng thái kiểm duyệt và tìm người chủ mới cho món đồ.</p></div><button class="button primary" data-action="post">${icon('plus')} Đăng tin mới</button></div><div class="listing-grid">${state.mine.length ? [...state.mine].reverse().map(l => productCard(l, true)).join('') : empty('Món đồ đầu tiên của bạn?', 'Tủ đồ, góc sách hay chiếc bàn cũ đều có thể bắt đầu một hành trình mới.', '<button class="button primary" data-action="post">Đăng tin ngay</button>', 'bag')}</div>`; }
async function showExchange(id) {
  if (!requireAuth(() => showExchange(id))) return;
  const mine = (await api('mine')).listings.filter(l => l.status === 'approved');
  showModal(`<h2 id="modal-title">Đề nghị trao đổi</h2><p class="dialog-subtitle">Chọn món đồ của bạn để bắt đầu cuộc trò chuyện với người bán.</p>${mine.length ? `<form id="exchange-form" data-listing="${escapeHtml(id)}"><div class="form-error" role="alert"></div><div class="form-field"><label for="offer-id">Món đồ bạn muốn đổi</label><select name="offerId" id="offer-id">${mine.map(l => `<option value="${escapeHtml(l.id)}">${escapeHtml(l.title)} — ${money(l.price)}</option>`).join('')}</select></div><p class="notice">Hai bên tự thỏa thuận tình trạng, giá trị và cách giao nhận qua tin nhắn. Chỉ hoàn tất giao dịch sau khi đã nhận và kiểm tra đồ.</p><button class="button primary full">${icon('exchange')} Gửi đề nghị trao đổi</button></form>` : empty('Bạn chưa có tin đăng phù hợp', 'Hãy đăng món đồ muốn trao đổi và đợi được duyệt trước nhé.', '<button class="button primary" data-action="post">Đăng món đồ của tôi</button>', 'exchange')}`);
}
async function startChat(id, offerId = '') {
  if (!requireAuth(() => startChat(id, offerId))) return;
  const { conversation } = await api('conversations', { listingId: id, offerId }); state.conversationId = conversation.id; closeModal(); await setView('messages');
}
function renderConversations() {
  $('#workspace').innerHTML = `<div class="workspace-title"><div><span class="eyebrow">KẾT NỐI TRỰC TIẾP</span><h1>Tin nhắn & giao dịch</h1><p>Tin nhắn tự cập nhật mỗi 5 giây. Để demo hai chiều, đăng nhập người bán ở trình duyệt hoặc cửa sổ ẩn danh khác.</p></div></div><div class="messages-shell"><aside class="conversation-list"><h3>Cuộc trò chuyện <span class="muted">(${state.conversations.length})</span></h3><div id="conversation-items"></div></aside><section class="chat-panel" id="chat-panel"><div class="chat-empty">${icon('chat')}<h3>Mỗi cuộc trò chuyện, một kết nối mới</h3><p>${state.conversations.length ? 'Chọn một cuộc trò chuyện để tiếp tục.' : 'Mở một sản phẩm và nhấn “Nhắn người bán” để bắt đầu.'}</p></div></section></div>`;
  renderConversationItems();
}
function renderConversationItems() { if (!$('#conversation-items')) return; $('#conversation-items').innerHTML = state.conversations.length ? [...state.conversations].reverse().map(c => `<button class="conversation-item ${c.id === state.conversationId ? 'active' : ''}" data-conversation="${escapeHtml(c.id)}"><img src="${imageSrc(c.listing)}" alt="" data-fallback="${escapeHtml(c.listing.category)}"><div><strong>${escapeHtml(c.other.name)}</strong><p>${escapeHtml(c.listing.title)}</p><p>${escapeHtml(c.lastMessage)}</p><small>${c.status === 'completed' ? '✓ Đã hoàn tất' : c.offerId ? '⇄ Đề nghị trao đổi' : 'Đang trao đổi'}</small></div></button>`).join('') : '<div class="chat-empty"><p>Chưa có cuộc trò chuyện.</p></div>'; }
async function openConversation(id, polling = false) {
  if (!polling) { state.conversationId = id; state.lastMessages = ''; renderConversationItems(); }
  const { conversation: c, messages } = await api(`conversations/${id}/messages`);
  if (state.view !== 'messages' || id !== state.conversationId) return;
  const signature = JSON.stringify([messages.map(m => m.id), c.status, c.reviewed]); if (polling && signature === state.lastMessages) return;
  const feed = $('#message-feed'); const stickToBottom = !polling || !feed || feed.scrollHeight - feed.scrollTop - feed.clientHeight < 80; const previousScroll = feed?.scrollTop || 0;
  const draft = $('#message-text')?.value || ''; const focused = document.activeElement?.id === 'message-text';
  $('#chat-panel').innerHTML = `<div class="chat-header">${avatar(c.other, true)}<div><h3>${escapeHtml(c.other.name)}</h3><p>${c.other.blocked ? 'Tài khoản đã bị khóa' : 'Thành viên đã xác thực email'}</p></div></div><div class="chat-product"><img src="${imageSrc(c.listing)}" alt="" data-fallback="${escapeHtml(c.listing.category)}"><div><strong>${escapeHtml(c.listing.title)}</strong><span>${priceLabel(c.listing)}</span>${c.offer ? `<br><span>⇄ Đổi với: ${escapeHtml(c.offer.title)}</span>` : ''}</div>${c.status === 'open' && c.sellerId === state.user.id ? `<button class="button soft compact" data-complete="${escapeHtml(id)}">${icon('check')} Xác nhận hoàn tất</button>` : ''}${c.status === 'completed' && c.buyerId === state.user.id && !c.reviewed ? `<button class="button soft compact" data-review="${escapeHtml(id)}">${icon('star')} Đánh giá người bán</button>` : ''}</div>${c.status === 'completed' ? '<div class="chat-system">✓ Giao dịch đã hoàn tất. Cảm ơn bạn đã cho món đồ một vòng đời mới.</div>' : '<div class="chat-system">Kiểm tra món đồ trực tiếp. Không chia sẻ mã OTP hoặc chuyển tiền cọc khi chưa xác minh.</div>'}<div class="message-feed" id="message-feed" role="log" aria-label="Nội dung cuộc trò chuyện" aria-live="polite">${messages.map(m => `<div class="bubble ${m.senderId === state.user.id ? 'mine' : ''}">${escapeHtml(m.text)}<time datetime="${escapeHtml(m.created)}">${new Date(m.created).toLocaleString('vi-VN', { hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit' })}</time></div>`).join('')}</div><form class="message-form" id="message-form" data-conversation="${escapeHtml(id)}"><label for="message-text" class="sr-only">Tin nhắn</label><input type="text" id="message-text" name="text" maxlength="2000" required placeholder="Nhắn một lời chào…" autocomplete="off"><button type="submit" class="button primary" aria-label="Gửi tin nhắn">${icon('send')}</button></form>`;
  $('#message-text').value = draft; if (focused) $('#message-text').focus(); $('#message-feed').scrollTop = stickToBottom ? $('#message-feed').scrollHeight : previousScroll; state.lastMessages = signature;
}
function showReview(id) { state.rating = 5; showModal(`<h2 id="modal-title">Trải nghiệm của bạn thế nào?</h2><p class="dialog-subtitle">Chia sẻ chân thực để cộng đồng giao dịch tin cậy hơn.</p><form id="review-form" data-conversation="${escapeHtml(id)}"><div class="form-error" role="alert"></div><div class="form-field"><span class="field-label">Đánh giá người bán</span><div class="rating-picker" role="group" aria-label="Số sao">${[1, 2, 3, 4, 5].map(n => `<button type="button" class="selected" data-rating="${n}" aria-label="${n} sao" aria-pressed="${n === 5}">★</button>`).join('')}</div></div><div class="form-field"><label for="review-comment">Nhận xét của bạn</label><textarea id="review-comment" name="comment" required minlength="3" maxlength="1000" placeholder="Sản phẩm, cách trao đổi và giao nhận…"></textarea></div><button type="submit" class="button primary full">Gửi đánh giá ${icon('star')}</button></form>`); }
function showReport(id) { if (!requireAuth(() => showReport(id))) return; showModal(`<h2 id="modal-title">Báo cáo tin đăng</h2><p class="dialog-subtitle">Cảm ơn bạn đã giúp Vòng Mới trở thành nơi giao dịch minh bạch.</p><form id="report-form" data-listing="${escapeHtml(id)}"><div class="form-error" role="alert"></div><div class="form-field"><label for="report-reason">Nội dung vi phạm</label><textarea id="report-reason" name="reason" required minlength="5" maxlength="1000" placeholder="Ví dụ: Ảnh không đúng sản phẩm, thông tin gây hiểu nhầm, hàng cấm…"></textarea></div><button class="button primary full">Gửi báo cáo</button></form>`); }
function confirmAction(title, description, label, callback) { state.confirmCallback = callback; showModal(`<h2 id="modal-title">${escapeHtml(title)}</h2><p class="dialog-subtitle">${escapeHtml(description)}</p><div class="confirmation-actions"><button class="button outline" data-action="close-modal">Quay lại</button><button class="button primary" data-action="confirm">${escapeHtml(label)}</button></div>`); }

function renderAdmin() {
  const a = state.admin; const pending = a.listings.filter(l => l.status === 'pending'); const reports = a.reports.filter(r => r.status === 'open');
  $('#workspace').innerHTML = `<div class="workspace-title"><div><span class="eyebrow">KHÔNG GIAN QUẢN TRỊ</span><h1>Xin chào, quản trị viên.</h1><p>Cùng giữ cho cộng đồng Vòng Mới minh bạch và đáng tin cậy.</p></div><button class="button outline compact" data-action="refresh-admin">Làm mới dữ liệu</button></div><div class="admin-stats"><div class="stat"><span>Tổng tin đăng</span><strong>${a.stats.posts}</strong><small>${pending.length} tin đang chờ duyệt</small></div><div class="stat"><span>Thành viên</span><strong>${a.stats.users}</strong><small>${a.users.filter(u => u.blocked).length} tài khoản bị khóa</small></div><div class="stat"><span>Giao dịch hoàn tất</span><strong>${a.stats.completed}</strong><small>Xác nhận bởi người bán</small></div><div class="stat"><span>Doanh thu phí đăng tin</span><strong>${money(a.stats.revenue)}</strong><small>Hiện miễn phí · Chưa thu phí đẩy tin</small></div></div><div class="tabs" role="tablist" aria-label="Quản trị">${[['pending', `Chờ duyệt (${pending.length})`], ['all', 'Tất cả tin đăng'], ['users', 'Tài khoản'], ['reports', `Báo cáo (${reports.length})`]].map(([id, name]) => `<button role="tab" aria-selected="${state.adminTab === id}" class="${state.adminTab === id ? 'active' : ''}" data-admin-tab="${id}">${name}</button>`).join('')}</div><div id="admin-table"></div>`;
  if (['pending', 'all'].includes(state.adminTab)) {
    const list = state.adminTab === 'pending' ? pending : [...a.listings].reverse();
    $('#admin-table').innerHTML = list.length ? `<div class="table-wrap"><table class="data-table"><thead><tr><th>Tin đăng</th><th>Người bán</th><th>Giá</th><th>Trạng thái</th><th>Kiểm duyệt</th></tr></thead><tbody>${list.map(l => `<tr><td><div class="table-product"><img src="${imageSrc(l)}" alt="" data-fallback="${escapeHtml(l.category)}"><div><button data-product="${escapeHtml(l.id)}">${escapeHtml(l.title)}</button><small>${categoryName(l.category)} · ${escapeHtml(l.location)}</small></div></div></td><td>${escapeHtml(l.seller.name)}</td><td>${priceLabel(l)}</td><td>${statusBadge(l.status)}</td><td><div class="table-actions">${l.status !== 'sold' ? `${l.status !== 'approved' ? `<button class="button soft" data-approve="${escapeHtml(l.id)}">Duyệt tin</button>` : ''}${l.status !== 'rejected' ? `<button class="button danger" data-reject="${escapeHtml(l.id)}">${l.status === 'approved' ? 'Gỡ tin' : 'Từ chối'}</button>` : ''}` : '<span class="muted">Đã hoàn tất</span>'}</div></td></tr>`).join('')}</tbody></table></div>` : empty('Đã xử lý hết tin chờ duyệt', 'Khi có tin mới, bạn sẽ thấy chúng tại đây.', '', 'check');
  }
  if (state.adminTab === 'users') $('#admin-table').innerHTML = `<div class="table-wrap"><table class="data-table"><thead><tr><th>Thành viên</th><th>Vai trò</th><th>Xác thực</th><th>Trạng thái</th><th>Quản lý</th></tr></thead><tbody>${a.users.map(u => `<tr><td><div class="table-product">${avatar(u, true)}<strong>${escapeHtml(u.name)}</strong></div></td><td>${u.role === 'admin' ? 'Quản trị viên' : 'Thành viên'}</td><td>${u.verified ? 'Đã xác thực email' : 'Chờ xác thực'}</td><td><span class="status-badge ${u.blocked ? 'status-rejected' : ''}">${u.blocked ? 'Đã khóa' : 'Hoạt động'}</span></td><td>${u.role !== 'admin' ? `<button class="button compact ${u.blocked ? 'soft' : 'danger'}" data-block-user="${escapeHtml(u.id)}" data-blocked="${!u.blocked}">${u.blocked ? 'Mở tài khoản' : 'Khóa tài khoản'}</button>` : '<span class="muted">Quản trị viên</span>'}</td></tr>`).join('')}</tbody></table></div>`;
  if (state.adminTab === 'reports') $('#admin-table').innerHTML = a.reports.length ? `<div class="table-wrap"><table class="data-table"><thead><tr><th>Tin bị báo cáo</th><th>Nội dung</th><th>Trạng thái</th><th>Xử lý</th></tr></thead><tbody>${[...a.reports].reverse().map(r => { const l = a.listings.find(l => l.id === r.listingId); return `<tr><td><button data-product="${escapeHtml(r.listingId)}">${escapeHtml(l?.title || 'Tin đăng')}</button></td><td>${escapeHtml(r.reason)}</td><td>${({ open: 'Chờ xử lý', resolved: 'Đã xử lý', dismissed: 'Không vi phạm' })[r.status]}</td><td><div class="table-actions">${r.status === 'open' ? `<button class="button soft" data-resolve-report="${escapeHtml(r.id)}" data-status="resolved">Đã xử lý</button><button class="button outline" data-resolve-report="${escapeHtml(r.id)}" data-status="dismissed">Bỏ qua</button>${l?.status === 'approved' ? `<button class="button danger" data-reject="${escapeHtml(l.id)}">Gỡ tin</button>` : ''}` : '—'}</div></td></tr>`; }).join('')}</tbody></table></div>` : empty('Cộng đồng đang yên bình', 'Chưa có báo cáo vi phạm nào được gửi.', '', 'shield');
}
async function refreshAdmin() { state.admin = await api('admin'); renderAdmin(); }
function showReject(id) { showModal(`<h2 id="modal-title">Từ chối / Gỡ tin đăng</h2><p class="dialog-subtitle">Nêu rõ lý do để người đăng hiểu và điều chỉnh.</p><form id="reject-form" data-listing="${escapeHtml(id)}"><div class="form-error" role="alert"></div><div class="form-field"><label for="reject-reason">Lý do</label><textarea id="reject-reason" name="reason" minlength="5" maxlength="500" required placeholder="Ví dụ: Thông tin sản phẩm không chính xác…"></textarea></div><button class="button danger full" type="submit">Xác nhận từ chối</button></form>`); }
function showInfo(type) {
  const content = {
    guide: ['Giao dịch an tâm, kết nối bền lâu', '<h3>1. Tìm hiểu trước khi quyết định</h3><p>Đọc kỹ mô tả và tình trạng sản phẩm. Nhắn tin để hỏi ảnh chi tiết, khuyết điểm, phụ kiện và lịch sử sử dụng. Tham khảo đánh giá từ các giao dịch đã hoàn tất.</p><h3>2. Hẹn gặp tại nơi công cộng</h3><p>Ưu tiên địa điểm sáng, đông người. Kiểm tra kỹ sản phẩm trước khi thanh toán hoặc trao đổi. Hai bên tự thỏa thuận chi phí và hình thức giao nhận.</p><h3>3. Giữ thông tin cá nhân an toàn</h3><p>Không chia sẻ mật khẩu, mã OTP hay thông tin tài khoản ngân hàng. Tránh chuyển cọc khi chưa xác minh được sản phẩm và người bán. Vòng Mới không có dịch vụ giữ tiền hoặc thanh toán hộ.</p><h3>4. Hoàn tất và đánh giá</h3><p>Sau khi nhận đồ, người bán xác nhận giao dịch trong Tin nhắn. Người mua có thể đánh giá một lần cho mỗi giao dịch. Gặp tin đăng đáng ngờ? Dùng nút “Báo cáo tin đăng”.</p>'],
    rules: ['Một cộng đồng minh bạch', '<h3>Đăng đúng, đăng thật</h3><p>Chỉ đăng đồ bạn sở hữu và được phép giao dịch. Sử dụng ảnh thực tế, nêu rõ mức độ mới, lỗi hỏng, giá và địa điểm. Không đăng số điện thoại hoặc địa chỉ nhà riêng trong phần mô tả công khai.</p><h3>Những nội dung không được chấp nhận</h3><p>Hàng cấm, hàng giả, đồ trộm cắp, vũ khí, chất cấm, giấy tờ cá nhân, nội dung lừa đảo hoặc xâm phạm quyền của người khác.</p><h3>Kiểm duyệt và xử lý vi phạm</h3><p>Tin mới cần được duyệt trước khi hiển thị. Quản trị viên có thể từ chối tin kèm lý do, gỡ tin vi phạm và khóa tài khoản. Người đăng có thể xem trạng thái tại “Tin của tôi”.</p><h3>Trao đổi có trách nhiệm</h3><p>Trung thực về tình trạng món đồ, tôn trọng lịch hẹn và chỉ xác nhận hoàn tất khi cả hai bên đã nhận đồ như thỏa thuận.</p>'],
    privacy: ['Thông tin của bạn', '<h3>Thông tin được lưu</h3><p>Ứng dụng lưu tên, email, mật khẩu đã băm, tin đăng, ảnh, tin nhắn, giao dịch, đánh giá và báo cáo. Tên và tin đăng đã duyệt hiển thị công khai; email và mật khẩu không nằm trong API sản phẩm.</p><h3>Phiên đăng nhập</h3><p>Cookie phiên chỉ được gửi đến máy chủ, không đọc được bằng JavaScript và hết hạn sau 24 giờ. Đăng xuất để kết thúc phiên trên thiết bị dùng chung.</p><h3>Tin nhắn và quyền truy cập</h3><p>Chỉ hai người tham gia cuộc trò chuyện được đọc và gửi tin. Quản trị viên quản lý tài khoản, tin đăng và báo cáo; giao diện quản trị không cung cấp nội dung tin nhắn.</p><h3>Dữ liệu trải nghiệm</h3><p>Trong bản demo, dùng dữ liệu thử nghiệm và không nhập thông tin nhạy cảm. Ảnh sản phẩm mẫu tải từ Unsplash; ảnh bạn tải lên được lưu cùng dữ liệu ứng dụng. Chưa có tính năng tự xóa tài khoản.</p>']
  }[type]; showModal(`<div class="modal-eyebrow">VÒNG MỚI ĐỒNG HÀNH CÙNG BẠN</div><h2 id="modal-title">${content[0]}</h2><div class="guide-body">${content[1]}</div>`, 'medium');
}

document.addEventListener('error', e => { if (e.target instanceof HTMLImageElement) fallbackImage(e.target); }, true);
document.addEventListener('click', async e => {
  const b = e.target.closest('button, a.brand'); if (!b) return;
  try {
    if (b.matches('a.brand')) { e.preventDefault(); resetFilters(); await setView('home'); return; }
    if (b.dataset.view) { await setView(b.dataset.view); return; }
    if (b.dataset.menuView) { closeModal(); await setView(b.dataset.menuView); return; }
    if (b.dataset.category) { state.category = b.dataset.category; if (!['home', 'exchange', 'favorites'].includes(state.view)) await setView('home'); refreshMarket(); $('#marketplace').scrollIntoView({ behavior: 'smooth', block: 'start' }); return; }
    if (b.dataset.product) { await showProduct(b.dataset.product); return; }
    if (b.dataset.favorite) { await toggleFavorite(b.dataset.favorite); return; }
    if (b.dataset.removeFilter) { const key = b.dataset.removeFilter; if (key === 'price') { state.min = ''; state.max = ''; } else state[key] = key === 'category' ? 'all' : ['condition', 'exchange'].includes(key) ? false : ''; $('#search').value = state.query; refreshMarket(); return; }
    if (b.dataset.demo) { const who = b.dataset.demo; if (!state.authNext) state.authNext = () => setView(who === 'admin' ? 'admin' : 'messages'); $('#auth-email').value = who + '@vongmoi.vn'; $('#auth-password').value = who === 'admin' ? 'Admin@123' : 'Demo@123'; $('#auth-form').requestSubmit(); return; }
    if (b.dataset.thumbnail !== undefined) { const index = Number(b.dataset.thumbnail); $('#detail-main-image').src = state.product.images[index]; delete $('#detail-main-image').dataset.failed; $$('.detail-thumbs button').forEach((el, i) => el.classList.toggle('active', i === index)); return; }
    if (b.dataset.removeImage !== undefined) { state.images.splice(Number(b.dataset.removeImage), 1); renderImagePreviews(); return; }
    if (b.dataset.chatListing) { await startChat(b.dataset.chatListing); return; }
    if (b.dataset.exchangeListing) { await showExchange(b.dataset.exchangeListing); return; }
    if (b.dataset.reportListing) { showReport(b.dataset.reportListing); return; }
    if (b.dataset.conversation) { await openConversation(b.dataset.conversation); return; }
    if (b.dataset.complete) { const id = b.dataset.complete; confirmAction('Xác nhận giao dịch hoàn tất?', 'Chỉ xác nhận sau khi hai bên đã nhận đồ và thanh toán hoặc trao đổi xong. Sản phẩm sẽ được đánh dấu đã giao dịch.', 'Đã giao dịch xong', async () => { await api(`conversations/${id}/complete`, {}); await refreshListings(); await openConversation(id); toast('Giao dịch đã hoàn tất. Cảm ơn bạn!'); }); return; }
    if (b.dataset.sold) { const id = b.dataset.sold; confirmAction('Đánh dấu sản phẩm đã giao dịch?', 'Sản phẩm sẽ không còn xuất hiện trong tìm kiếm. Nếu giao dịch qua Vòng Mới, hãy xác nhận trong Tin nhắn để người mua có thể đánh giá.', 'Đánh dấu đã giao dịch', async () => { await api(`listings/${id}/sold`, {}); await refreshListings(); await setView('mine', false); toast('Đã cập nhật tin đăng.'); }); return; }
    if (b.dataset.review) { showReview(b.dataset.review); return; }
    if (b.dataset.rating) { state.rating = Number(b.dataset.rating); $$('.rating-picker button').forEach(el => { el.classList.toggle('selected', Number(el.dataset.rating) <= state.rating); el.setAttribute('aria-pressed', Number(el.dataset.rating) === state.rating); }); return; }
    if (b.dataset.adminTab) { state.adminTab = b.dataset.adminTab; renderAdmin(); return; }
    if (b.dataset.approve) { b.disabled = true; await api(`admin/listings/${b.dataset.approve}`, { status: 'approved' }); await refreshListings(); await refreshAdmin(); toast('Đã duyệt tin. Sản phẩm đã được hiển thị.'); return; }
    if (b.dataset.reject) { showReject(b.dataset.reject); return; }
    if (b.dataset.blockUser) { const id = b.dataset.blockUser, blocked = b.dataset.blocked === 'true'; confirmAction(blocked ? 'Khóa tài khoản này?' : 'Mở lại tài khoản?', blocked ? 'Người dùng sẽ bị đăng xuất, không thể đăng nhập và tin đăng của họ sẽ tạm ẩn.' : 'Người dùng có thể đăng nhập và tiếp tục giao dịch.', blocked ? 'Khóa tài khoản' : 'Mở tài khoản', async () => { await api(`admin/users/${id}`, { blocked }); await refreshListings(); await refreshAdmin(); toast('Đã cập nhật trạng thái tài khoản.'); }); return; }
    if (b.dataset.resolveReport) { b.disabled = true; await api(`admin/reports/${b.dataset.resolveReport}`, { status: b.dataset.status }); await refreshAdmin(); toast('Đã cập nhật báo cáo.'); return; }
    switch (b.dataset.action) {
      case 'close-modal': closeModal(); break;
      case 'account': showAccount(); break;
      case 'login': showAuth(); break;
      case 'register': showAuth(true); break;
      case 'verify-existing': showVerify($('#auth-email')?.value || ''); break;
      case 'resend': { const email = $('#verify-email').value; if (!$('#verify-email').reportValidity()) return; b.disabled = true; const result = await api('resend', { email }); showVerify(email, result.developmentCode); toast(result.message); break; }
      case 'logout': await api('logout', {}); state.user = null; state.authNext = null; state.conversationId = null; state.favorites.clear(); closeModal(); await setView('home'); toast('Bạn đã đăng xuất. Hẹn gặp lại!'); break;
      case 'post': showPost(); break;
      case 'messages': await setView('messages'); break;
      case 'favorites': await setView('favorites'); break;
      case 'explore': if (state.view !== 'home') await setView('home', false); $('#marketplace').scrollIntoView({ behavior: 'smooth' }); break;
      case 'reset': resetFilters(); break;
      case 'load-more': state.limit += 8; renderProducts(); break;
      case 'filters': $('#filters').classList.toggle('mobile-open'); break;
      case 'apply-price': { const min = $('#price-min').value, max = $('#price-max').value; if (!$('#price-min').reportValidity() || !$('#price-max').reportValidity()) return; if (min !== '' && max !== '' && Number(min) > Number(max)) { toast('Giá tối thiểu không được lớn hơn giá tối đa.', true); return; } state.min = min; state.max = max; refreshMarket(); break; }
      case 'location': showModal(`<h2 id="modal-title">Tìm đồ gần bạn</h2><p class="dialog-subtitle">Gặp trực tiếp, xem đồ tận mắt.</p><form id="location-form"><div class="form-field"><label for="location-modal">Khu vực</label><select id="location-modal" name="location"><option value="">Toàn quốc</option>${locations.map(l => `<option ${l === state.location ? 'selected' : ''}>${escapeHtml(l)}</option>`).join('')}</select></div><button class="button primary full">Áp dụng khu vực</button></form>`); break;
      case 'refresh-admin': await refreshAdmin(); toast('Dữ liệu đã được cập nhật.'); break;
      case 'confirm': { b.disabled = true; const callback = state.confirmCallback; await callback(); closeModal(); break; }
      case 'guide': case 'rules': case 'privacy': showInfo(b.dataset.action); break;
    }
  } catch (error) { b.disabled = false; toast(error.message, true); }
});
document.addEventListener('change', async e => {
  try {
    if (e.target.name === 'category') { state.category = e.target.value; refreshMarket(); }
    if (e.target.id === 'location-filter') { state.location = e.target.value; refreshMarket(); }
    if (e.target.id === 'condition-filter') { state.condition = e.target.checked; refreshMarket(); }
    if (e.target.id === 'exchange-filter') { state.exchange = e.target.checked; refreshMarket(); }
    if (e.target.id === 'sort') { state.sort = e.target.value; renderProducts(); }
    if (e.target.id === 'post-mode') { $('#post-price').min = e.target.value === 'exchange' ? '0' : '1000'; }
    if (e.target.id === 'product-images') { const generation = state.dialogGeneration; const files = [...e.target.files]; if (state.images.length + files.length > 4) { toast('Mỗi tin đăng tối đa 4 ảnh.', true); e.target.value = ''; return; } const submit = $('#post-form button[type="submit"]'); submit.disabled = true; try { for (const file of files) { const src = await optimizeImage(file); if (generation !== state.dialogGeneration) return; state.images.push(src); renderImagePreviews(); } } finally { submit.disabled = false; e.target.value = ''; } }
  } catch (error) { toast(error.message, true); }
});
document.addEventListener('submit', async e => {
  e.preventDefault(); const form = e.target; if (!(form instanceof HTMLFormElement) || form.dataset.busy) return;
  const values = Object.fromEntries(new FormData(form)); const buttons = $$('button[type="submit"],button:not([type])', form); form.dataset.busy = 'true'; buttons.forEach(b => b.disabled = true); $('.form-error', form)?.replaceChildren();
  try {
    switch (form.id) {
      case 'search-form': state.query = String(values.q || '').trim(); if (!['home', 'exchange', 'favorites'].includes(state.view)) await setView('home', false); refreshMarket(); $('#marketplace').scrollIntoView({ behavior: 'smooth' }); break;
      case 'auth-form': { const result = await api(form.dataset.mode, values); if (form.dataset.mode === 'register') showVerify(result.email, result.developmentCode); else await afterLogin(result.user); break; }
      case 'verify-form': await afterLogin((await api('verify', values)).user); break;
      case 'post-form': { if (!state.images.length) throw new Error('Vui lòng thêm ít nhất một ảnh thực tế.'); await api('listings', { ...values, price: Number(values.price), condition: Number(values.condition), images: state.images }); showModal(`<div class="form-success"><span class="round-icon">${icon('check')}</span><h2 id="modal-title">Món đồ đã sẵn sàng!</h2><p>Tin đăng đã được gửi để kiểm duyệt.<br>Bạn có thể theo dõi trạng thái trong “Tin của tôi”.</p><button class="button primary" data-menu-view="mine">Xem tin của tôi ${icon('arrow')}</button></div>`); break; }
      case 'exchange-form': await startChat(form.dataset.listing, values.offerId); break;
      case 'message-form': { await api(`conversations/${form.dataset.conversation}/messages`, { text: values.text }); $('#message-text').value = ''; await openConversation(form.dataset.conversation, true); $('#message-text').focus(); break; }
      case 'review-form': await api('reviews', { conversationId: form.dataset.conversation, rating: state.rating, comment: values.comment }); closeModal(); await refreshListings(); await openConversation(form.dataset.conversation); toast('Cảm ơn đánh giá của bạn!'); break;
      case 'report-form': await api('reports', { listingId: form.dataset.listing, reason: values.reason }); closeModal(); toast('Đã gửi báo cáo. Quản trị viên sẽ xem xét.'); break;
      case 'reject-form': await api(`admin/listings/${form.dataset.listing}`, { status: 'rejected', reason: values.reason }); closeModal(); await refreshListings(); await refreshAdmin(); toast('Đã từ chối tin và gửi lý do cho người đăng.'); break;
      case 'location-form': state.location = values.location; closeModal(); if (!['home', 'exchange', 'favorites'].includes(state.view)) await setView('home', false); refreshMarket(); $('#marketplace').scrollIntoView({ behavior: 'smooth' }); break;
    }
  } catch (error) { if (form.id === 'message-form' || form.id === 'search-form') toast(error.message, true); else formError(form, error.message); }
  finally { delete form.dataset.busy; buttons.forEach(b => b.disabled = false); }
});
modal.addEventListener('click', e => { if (e.target === modal) { const rect = modal.getBoundingClientRect(); if (e.clientX < rect.left || e.clientX > rect.right || e.clientY < rect.top || e.clientY > rect.bottom) closeModal(); } });
modal.addEventListener('cancel', () => { state.dialogGeneration++; });
setInterval(async () => {
  if (state.view !== 'messages' || !state.user || document.hidden || refreshBusy || $('#message-form')?.dataset.busy) return;
  refreshBusy = true;
  try { state.conversations = (await api('conversations')).conversations; if (state.view === 'messages') { renderConversationItems(); if (state.conversationId) await openConversation(state.conversationId, true); } }
  catch (error) { if (error.status === 401) { state.user = null; state.conversationId = null; state.favorites.clear(); await setView('home', false); toast('Phiên đăng nhập đã kết thúc. Vui lòng đăng nhập lại.', true); } }
  finally { refreshBusy = false; }
}, 5000);
async function init() {
  $$('img').filter(img => img.complete && !img.naturalWidth && !img.dataset.failed).forEach(fallbackImage);
  $('#year').textContent = new Date().getFullYear(); renderFilters(); $('#listing-grid').innerHTML = loading();
  try { const [me, listings] = await Promise.all([api('me'), api('listings')]); state.user = me.user; state.demo = me.demo; state.listings = listings.listings; await refreshFavorites(); renderFilters(); renderProducts(); const view = location.hash.slice(1); if (['exchange', 'favorites', 'mine', 'messages', 'admin'].includes(view)) await setView(view, false); }
  catch (error) { $('#listing-grid').innerHTML = empty('Chưa kết nối được với Vòng Mới', escapeHtml(error.message), '<button class="button outline" data-action="reload">Thử lại</button>'); }
}
document.addEventListener('click', e => { if (e.target.closest('[data-action="reload"]')) init(); });
init();
