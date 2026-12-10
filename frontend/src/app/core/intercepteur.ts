import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { Session } from './session';

/** Ajoute le jeton CSRF aux requêtes qui modifient ; renvoie vers la connexion quand la session a expiré. */
export const intercepteur: HttpInterceptorFn = (req, next) => {
  const session = inject(Session);
  const router = inject(Router);
  const csrf = session.etat()?.csrf;
  if (req.method !== 'GET' && csrf?.entete && csrf.jeton) {
    req = req.clone({ setHeaders: { [csrf.entete]: csrf.jeton } });
  }
  return next(req).pipe(catchError(err => {
    if (err.status === 401 && !req.url.startsWith('/web-api/session')) {
      session.etat.set(null);
      router.navigateByUrl('/connexion');
    }
    return throwError(() => err);
  }));
};
