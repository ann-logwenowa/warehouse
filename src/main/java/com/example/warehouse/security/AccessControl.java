package com.example.warehouse.security;

import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.AccessDeniedException;
import com.example.warehouse.model.Role;

import java.util.logging.Logger;

/** Central place for permission checks. Stateless: the acting user is always a parameter. */
public final class AccessControl {

	private static final Logger LOG = Logger.getLogger(AccessControl.class.getName());

	/** Any logged-in, active user may proceed. */
	public void requireAuthenticated(UserView actor) {
		if (actor == null || !actor.active()) {
			LOG.warning("Access denied: no active user");
			throw new AccessDeniedException("Login required");
		}
	}

	/** Only users having one of the listed roles may proceed. */
	public void requireRole(UserView actor, Role... allowed) {
		requireAuthenticated(actor);
		for (Role role : allowed) {
			if (actor.role() == role) {
				return;
			}
		}
		LOG.warning("Access denied for user '" + actor.username() + "' with role " + actor.role());
		throw new AccessDeniedException("Your role does not allow this action");
	}
}