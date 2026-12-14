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
    async function send(method, path, options) {
        try {
            return await fetch(path, { method, ...options });
        } catch (networkError) {
            throw new ApiError(0, 'Cannot reach the server. Check that the application is running.');
        }
    }

    /** Builds an ApiError from a failed response and reports an expired session. */
    async function toError(response, auth) {
        const text = await response.text();
        let data = null;
        if (text) {
            try {
                data = JSON.parse(text);
            } catch (parseError) {
                data = null;
            }
        }
        if (response.status === 401 && auth) {
            onUnauthorized();
        }
        const message = data && data.error ? data.error : 'Request failed (' + response.status + ')';
        return new ApiError(response.status, message);
    }

    async function request(method, path, body, { auth = true } = {}) {
        const options = { headers: {} };
        if (body !== undefined) {
            options.headers['Content-Type'] = 'application/json';
            options.body = JSON.stringify(body);
        }
        const response = await send(method, path, options);
        if (!response.ok) {
            throw await toError(response, auth);
        }
        const text = await response.text();
        return text ? JSON.parse(text) : null;
    }

    /** Downloads a file; resolves to the file contents and the name the server suggested. */
    async function download(path) {
        const response = await send('GET', path, {});
        if (!response.ok) {
            throw await toError(response, true);
        }
        const disposition = response.headers.get('Content-Disposition') ?? '';
        const match = /filename="([^"]+)"/.exec(disposition);
        return { blob: await response.blob(), filename: match ? match[1] : 'report.csv' };
    }

    return {
        get: (path, options) => request('GET', path, undefined, options),
        post: (path, body, options) => request('POST', path, body, options),
        put: (path, body, options) => request('PUT', path, body, options),
        del: (path, options) => request('DELETE', path, undefined, options),
        download,
    };
}