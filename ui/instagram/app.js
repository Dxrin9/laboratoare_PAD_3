const API_URL = window.location.origin;
let currentUser = null;
let users = [];

// ============================================================
// USERS
// ============================================================
async function loadUsers() {
    try {
        const res = await fetch(`${API_URL}/api/users`);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        users = await res.json();
        
        const select = document.getElementById('user-select');
        select.innerHTML = '<option value="">-- Selectează --</option>' +
            users.map(u => `<option value="${u.username}">${u.username}</option>`).join('');
        
        // Restaurează userul salvat
        const saved = localStorage.getItem('currentUser');
        if (saved) {
            const user = users.find(u => u.username === saved);
            if (user) {
                select.value = user.username;
                currentUser = user;
            }
        }
    } catch (e) {
        console.error('Failed to load users:', e);
        showError('Nu pot încărca utilizatorii');
    }
}

function switchUser() {
    const select = document.getElementById('user-select');
    const username = select.value;
    if (!username) {
        currentUser = null;
        localStorage.removeItem('currentUser');
        return;
    }
    currentUser = users.find(u => u.username === username);
    localStorage.setItem('currentUser', username);
    refreshFeed();
}

function openAddUserModal() {
    document.getElementById('add-user-modal').classList.remove('hidden');
    document.getElementById('new-username').focus();
}

function closeAddUserModal() {
    document.getElementById('add-user-modal').classList.add('hidden');
    document.getElementById('new-username').value = '';
    document.getElementById('new-email').value = '';
}

async function createUser() {
    const username = document.getElementById('new-username').value.trim();
    const email = document.getElementById('new-email').value.trim();
    
    if (!username || !email) {
        alert('Completează username și email!');
        return;
    }
    
    try {
        const res = await fetch(`${API_URL}/api/users`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ username, email })
        });
        
        if (res.ok) {
            closeAddUserModal();
            await loadUsers();
            // Selectează automat userul nou creat
            const select = document.getElementById('user-select');
            select.value = username;
            switchUser();
        } else {
            const err = await res.text();
            alert(`Eroare: ${res.status} - ${err}`);
        }
    } catch (e) {
        alert('Eroare: ' + e.message);
    }
}

// ============================================================
// POSTS
// ============================================================
async function refreshFeed() {
    const container = document.getElementById('posts-container');
    
    try {
        // Feed global — toate postările (broadcast la toate blocuri)
        const res = await fetch(`${API_URL}/api/posts?userId=&page=0&size=50`);
        
        if (!res.ok) {
            // Dacă nu există userId, încearcă broadcast
            const allRes = await fetch(`${API_URL}/api/posts?page=0&size=50`);
            if (!allRes.ok) throw new Error(`HTTP ${allRes.status}`);
            const posts = await allRes.json();
            renderPosts(posts);
            return;
        }
        
        const posts = await res.json();
        renderPosts(posts);
    } catch (e) {
        console.error('Failed to load posts:', e);
        container.innerHTML = `<p class="empty">Eroare: ${e.message}</p>`;
    }
}

function renderPosts(posts) {
    const container = document.getElementById('posts-container');
    
    if (!posts || posts.length === 0) {
        container.innerHTML = '<p class="empty">Nicio postare încă. Creează una!</p>';
        return;
    }
    
    // Sortează după createdAt desc
    posts.sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt));
    
    container.innerHTML = posts.map(post => `
        <div class="post-card">
            <div class="post-header">
                <span class="post-author">👤 ${escapeHtml(post.userId)}</span>
                <span class="post-time">${formatTime(post.createdAt)}</span>
            </div>
            <div class="post-text">${escapeHtml(post.text)}</div>
            <div class="post-footer">
                <button onclick="likePost('${post.id}')" class="like-btn" ${!currentUser ? 'disabled' : ''}>
                    ❤️ ${post.likesCount || 0} like-uri
                </button>
            </div>
        </div>
    `).join('');
}

async function likePost(postId) {
    if (!currentUser) {
        alert('Selectează un utilizator mai întâi!');
        return;
    }
    
    try {
        const res = await fetch(`${API_URL}/api/posts/${postId}/like`, {
            method: 'PATCH'
        });
        
        if (res.ok) {
            await refreshFeed();
        } else {
            alert(`Eroare like: ${res.status}`);
        }
    } catch (e) {
        console.error('Like failed:', e);
    }
}

// ============================================================
// CREATE POST
// ============================================================
function openCreatePostModal() {
    if (!currentUser) {
        alert('Selectează un utilizator mai întâi!');
        return;
    }
    
    const modal = document.getElementById('create-post-modal');
    modal.classList.remove('hidden');
    
    // Pre-populează cu JSON
    const textarea = document.getElementById('post-content');
    textarea.value = JSON.stringify({
        userId: currentUser.username,
        text: ''
    }, null, 2);
    
    // Setează formatul JSON
    document.querySelector('input[name="format"][value="json"]').checked = true;
    
    // Ascultă schimbarea formatului
    document.querySelectorAll('input[name="format"]').forEach(radio => {
        radio.addEventListener('change', updatePostFormat);
    });
    
    textarea.focus();
}

function updatePostFormat() {
    const format = document.querySelector('input[name="format"]:checked').value;
    const textarea = document.getElementById('post-content');
    const currentValue = textarea.value;
    
    try {
        if (format === 'xml') {
            // JSON → XML
            const obj = JSON.parse(currentValue);
            textarea.value = `<PostDto>\n  <userId>${obj.userId || ''}</userId>\n  <text>${escapeXml(obj.text || '')}</text>\n</PostDto>`;
        } else {
            // XML → JSON
            const userIdMatch = currentValue.match(/<userId>(.*?)<\/userId>/);
            const textMatch = currentValue.match(/<text>(.*?)<\/text>/);
            textarea.value = JSON.stringify({
                userId: userIdMatch ? userIdMatch[1] : currentUser?.username || '',
                text: textMatch ? textMatch[1] : ''
            }, null, 2);
        }
    } catch (e) {
        console.error('Format conversion failed:', e);
    }
}

function closeCreatePostModal() {
    document.getElementById('create-post-modal').classList.add('hidden');
}

async function createPost() {
    const format = document.querySelector('input[name="format"]:checked').value;
    const content = document.getElementById('post-content').value;
    const contentType = format === 'json' ? 'application/json' : 'application/xml';
    
    try {
        const res = await fetch(`${API_URL}/api/posts`, {
            method: 'POST',
            headers: {
                'Content-Type': contentType,
                'Accept': 'application/json'
            },
            body: content
        });
        
        if (res.ok) {
            closeCreatePostModal();
            await refreshFeed();
        } else {
            const err = await res.text();
            alert(`Eroare: ${res.status} - ${err}`);
        }
    } catch (e) {
        alert('Eroare: ' + e.message);
    }
}

// ============================================================
// HELPERS
// ============================================================
function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

function escapeXml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;');
}

function formatTime(iso) {
    try {
        const date = new Date(iso);
        const now = new Date();
        const diffMs = now - date;
        const diffMin = Math.floor(diffMs / 60000);
        
        if (diffMin < 1) return 'acum';
        if (diffMin < 60) return `acum ${diffMin} min`;
        const diffH = Math.floor(diffMin / 60);
        if (diffH < 24) return `acum ${diffH}h`;
        return date.toLocaleDateString('ro-RO');
    } catch (e) {
        return iso;
    }
}

function showError(msg) {
    const container = document.getElementById('posts-container');
    container.innerHTML = `<p class="empty" style="color: red;">${msg}</p>`;
}

// ============================================================
// INIT
// ============================================================
document.addEventListener('DOMContentLoaded', async () => {
    await loadUsers();
    document.getElementById('user-select').addEventListener('change', switchUser);
    await refreshFeed();
    
    // Auto-refresh la 10s
    setInterval(refreshFeed, 10000);
});