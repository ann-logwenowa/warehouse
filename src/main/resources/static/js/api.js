export class ApiError extends Error {
    constructor(status, message) {
        super(message);
        this.name = 'ApiError';
        this.status = status;
    }
}

/**
 * Creates the object used by all views to talk to the server.
 * onUnauthorized is called when a request that needs a login gets 401
 * (for example the session expired); then the app shows the login screen.
 */
export function createApi(onUnauthorized) {
    async function request(method, path, body, { auth = true } = {}) {
        const options = { method, headers: {} };
        if (body !== undefined) {
            options.headers['Content-Type'] = 'application/json';
            options.body = JSON.stringify(body);
        }

        let response;
        try {
            response = await fetch(path, options);
        } catch (networkError) {
            throw new ApiError(0, 'Cannot reach the server. Check that the application is running.');
        }

        const text = await response.text();
        let data = null;
        if (text) {
            try {
                data = JSON.parse(text);
            } catch (parseError) {
                data = null;
            }
        }

        if (!response.ok) {
            const message = data && data.error ? data.error : 'Request failed (' + response.status + ')';
            if (response.status === 401 && auth) {
                onUnauthorized();
            }
            throw new ApiError(response.status, message);
        }
        return data;
    }

    return {
        get: (path, options) => request('GET', path, undefined, options),
        post: (path, body, options) => request('POST', path, body, options),
        put: (path, body, options) => request('PUT', path, body, options),
        del: (path, options) => request('DELETE', path, undefined, options),
    };
}