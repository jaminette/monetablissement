// ===== CONFIGURATION GLOBALE =====
const API_BASE_URL = 'http://localhost:8000/api';
let currentUser = null;

// ===== UTILITAIRES =====
const Utils = {
    // Affichage des alertes
    showAlert: function(message, type = 'info') {
        const alertDiv = document.createElement('div');
        alertDiv.className = `alert alert-${type} fade-in`;
        alertDiv.innerHTML = `
            ${message}
            <button type="button" class="btn-close" onclick="this.parentElement.remove()">×</button>
        `;
        
        const container = document.querySelector('.content-area') || document.body;
        container.insertBefore(alertDiv, container.firstChild);
        
        // Auto-suppression après 5 secondes
        setTimeout(() => {
            if (alertDiv.parentElement) {
                alertDiv.remove();
            }
        }, 5000);
    },

    // Format de date
    formatDate: function(dateString) {
        const options = { 
            year: 'numeric', 
            month: 'long', 
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        };
        return new Date(dateString).toLocaleDateString('fr-FR', options);
    },

    // Format de date simple
    formatDateSimple: function(dateString) {
        return new Date(dateString).toLocaleDateString('fr-FR');
    },

    // Loader
    showLoader: function(show = true) {
        let loader = document.getElementById('loader');
        if (!loader) {
            loader = document.createElement('div');
            loader.id = 'loader';
            loader.innerHTML = '<div class="spinner"></div>';
            loader.style.cssText = `
                position: fixed;
                top: 0;
                left: 0;
                width: 100%;
                height: 100%;
                background: rgba(255,255,255,0.8);
                display: flex;
                justify-content: center;
                align-items: center;
                z-index: 9999;
            `;
            document.body.appendChild(loader);
        }
        loader.style.display = show ? 'flex' : 'none';
    },

    // Validation email
    isValidEmail: function(email) {
        return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
    },

    // Stockage local
    storage: {
        set: function(key, value) {
            localStorage.setItem(key, JSON.stringify(value));
        },
        get: function(key) {
            const item = localStorage.getItem(key);
            try {
                return JSON.parse(item);
            } catch (e) {
                return null;
            }
        },
        remove: function(key) {
            localStorage.removeItem(key);
        }
    }
};

// ===== GESTION DE L'AUTHENTIFICATION =====
const Auth = {
    // Connexion
    login: async function(email, motDePasse) {
        try {
            Utils.showLoader(true);
            const response = await fetch(`${API_BASE_URL}/auth/login`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json'
                },
                credentials: 'include',
                body: JSON.stringify({ email, motDePasse })
            });

            const data = await response.json();
            
            if (response.ok) {
                currentUser = data;
                Utils.storage.set('currentUser', data);
                Utils.showAlert('Connexion réussie !', 'success');
                this.redirectToRoleDashboard(data.role);
            } else {
                Utils.showAlert(data.message || 'Erreur de connexion', 'danger');
            }
        } catch (error) {
            console.error('Erreur de connexion:', error);
            Utils.showAlert('Erreur de connexion au serveur', 'danger');
        } finally {
            Utils.showLoader(false);
        }
    },

    // Déconnexion
    logout: async function() {
        try {
            await fetch(`${API_BASE_URL}/auth/logout`, {
                method: 'POST',
                credentials: 'include'
            });
        } catch (error) {
            console.error('Erreur de déconnexion:', error);
        } finally {
            currentUser = null;
            Utils.storage.remove('currentUser');
            window.location.href = '/login.html';
        }
    },

    // Vérification de l'utilisateur actuel
    getCurrentUser: function() {
        if (!currentUser) {
            currentUser = Utils.storage.get('currentUser');
        }
        return currentUser;
    },

    // Redirection selon le rôle
    redirectToRoleDashboard: function(role) {
        const dashboards = {
            'STUDENT': '/eleve.html',
            'TEACHER': '/enseignant.html',
            'PARENT': '/parent.html',
            'ADMIN': '/dirigeant.html'
        };
        window.location.href = dashboards[role] || '/dashboard.html';
    },

    // Vérification d'authentification
    checkAuth: function() {
        const user = this.getCurrentUser();
        if (!user && !window.location.pathname.includes('login.html')) {
            window.location.href = '/login.html';
            return false;
        }
        return user;
    }
};

// ===== REQUÊTES API =====
const API = {
    // Requête GET
    get: async function(endpoint) {
        try {
            const response = await fetch(`${API_BASE_URL}${endpoint}`, {
                credentials: 'include'
            });
            
            if (response.status === 401) {
                Auth.logout();
                return null;
            }
            
            return await response.json();
        } catch (error) {
            console.error('Erreur API GET:', error);
            Utils.showAlert('Erreur de récupération des données', 'danger');
            return null;
        }
    },

    // Requête POST
    post: async function(endpoint, data) {
        try {
            const response = await fetch(`${API_BASE_URL}${endpoint}`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json'
                },
                credentials: 'include',
                body: JSON.stringify(data)
            });

            if (response.status === 401) {
                Auth.logout();
                return null;
            }

            return await response.json();
        } catch (error) {
            console.error('Erreur API POST:', error);
            Utils.showAlert('Erreur lors de l\'envoi des données', 'danger');
            return null;
        }
    },

    // Requête PUT
    put: async function(endpoint, data) {
        try {
            const response = await fetch(`${API_BASE_URL}${endpoint}`, {
                method: 'PUT',
                headers: {
                    'Content-Type': 'application/json'
                },
                credentials: 'include',
                body: JSON.stringify(data)
            });

            if (response.status === 401) {
                Auth.logout();
                return null;
            }

            return await response.json();
        } catch (error) {
            console.error('Erreur API PUT:', error);
            Utils.showAlert('Erreur lors de la modification', 'danger');
            return null;
        }
    },

    // Requête DELETE
    delete: async function(endpoint) {
        try {
            const response = await fetch(`${API_BASE_URL}${endpoint}`, {
                method: 'DELETE',
                credentials: 'include'
            });

            if (response.status === 401) {
                Auth.logout();
                return null;
            }

            return response.ok;
        } catch (error) {
            console.error('Erreur API DELETE:', error);
            Utils.showAlert('Erreur lors de la suppression', 'danger');
            return false;
        }
    }
};

// ===== GESTION DE L'INTERFACE =====
const UI = {
    // Mise à jour de l'information utilisateur
    updateUserInfo: function() {
        const user = Auth.getCurrentUser();
        if (user) {
            const userNameElements = document.querySelectorAll('.user-name');
            const userRoleElements = document.querySelectorAll('.user-role');
            
            userNameElements.forEach(el => {
                el.textContent = `${user.prenom} ${user.nom}`;
            });
            
            userRoleElements.forEach(el => {
                const roles = {
                    'STUDENT': 'Élève',
                    'TEACHER': 'Enseignant',
                    'PARENT': 'Parent',
                    'ADMIN': 'Dirigeant'
                };
                el.textContent = roles[user.role] || user.role;
            });
        }
    },

    // Gestion des modaux
    modal: {
        show: function(modalId) {
            const modal = document.getElementById(modalId);
            if (modal) {
                modal.classList.add('show');
            }
        },
        hide: function(modalId) {
            const modal = document.getElementById(modalId);
            if (modal) {
                modal.classList.remove('show');
            }
        }
    },

    // Gestion des onglets
    tabs: {
        show: function(tabId) {
            // Cacher tous les contenus d'onglets
            document.querySelectorAll('.tab-pane').forEach(pane => {
                pane.classList.add('d-none');
            });
            
            // Désactiver tous les onglets
            document.querySelectorAll('.nav-link').forEach(link => {
                link.classList.remove('active');
            });
            
            // Afficher l'onglet sélectionné
            const targetPane = document.getElementById(tabId);
            const targetTab = document.querySelector(`[data-tab="${tabId}"]`);
            
            if (targetPane) targetPane.classList.remove('d-none');
            if (targetTab) targetTab.classList.add('active');
        }
    },

    // Génération de tableaux
    table: {
        create: function(data, columns, containerId) {
            const container = document.getElementById(containerId);
            if (!container || !data) return;

            let html = `
                <table class="table">
                    <thead>
                        <tr>
                            ${columns.map(col => `<th>${col.label}</th>`).join('')}
                        </tr>
                    </thead>
                    <tbody>
            `;

            data.forEach(item => {
                html += '<tr>';
                columns.forEach(col => {
                    let value = item[col.key];
                    if (col.format) {
                        value = col.format(value, item);
                    }
                    html += `<td>${value || '-'}</td>`;
                });
                html += '</tr>';
            });

            html += '</tbody></table>';
            container.innerHTML = html;
        }
    }
};

// ===== INITIALISATION GLOBALE =====
document.addEventListener('DOMContentLoaded', function() {
    // Vérification de l'authentification (sauf pour la page de login)
    if (!window.location.pathname.includes('login.html')) {
        Auth.checkAuth();
        UI.updateUserInfo();
    }

    // Gestion des clics sur les liens de déconnexion
    document.addEventListener('click', function(e) {
        if (e.target.classList.contains('logout-btn')) {
            e.preventDefault();
            if (confirm('Êtes-vous sûr de vouloir vous déconnecter ?')) {
                Auth.logout();
            }
        }
    });

    // Gestion des modaux
    document.addEventListener('click', function(e) {
        // Fermeture des modaux
        if (e.target.classList.contains('modal') || e.target.classList.contains('modal-close')) {
            e.target.closest('.modal').classList.remove('show');
        }
        
        // Ouverture des modaux
        if (e.target.hasAttribute('data-modal')) {
            const modalId = e.target.getAttribute('data-modal');
            UI.modal.show(modalId);
        }
    });

    // Gestion des onglets
    document.addEventListener('click', function(e) {
        if (e.target.hasAttribute('data-tab')) {
            e.preventDefault();
            const tabId = e.target.getAttribute('data-tab');
            UI.tabs.show(tabId);
        }
    });

    // Gestion du menu mobile
    const menuToggle = document.querySelector('.menu-toggle');
    const sidebar = document.querySelector('.sidebar');
    
    if (menuToggle && sidebar) {
        menuToggle.addEventListener('click', function() {
            sidebar.classList.toggle('show');
        });
    }
});

// ===== EXPORT GLOBAL =====
window.MonEtab = {
    Auth,
    API,
    Utils,
    UI
};