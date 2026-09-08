/*
 * Serves the theme against a *running* client, in an ordinary browser.
 *
 * The theme already supports `#port=NNNN` to point at a client's interop server,
 * but that is cross-origin from a dev server and the interop server sends no CORS
 * headers, so every fetch fails with "Failed to fetch". Proxying instead keeps
 * everything same-origin, which also means the HttpOnly `lb_auth` cookie the
 * client sets is carried automatically.
 *
 *   1. run the client with a pinned port and code:
 *      LB_INTEROP_PORT=8099 LB_INTEROP_AUTH_CODE=devcode01 ./gradlew runClient
 *   2. visit http://localhost:8099/?lb_code=devcode01 once, to be handed the cookie
 *   3. npx vite --config vite.liveclient.config.ts --port 5174
 *   4. open http://localhost:5174/#/clickgui   (no ?port= - the proxy handles it)
 *
 * This is a development aid, not part of the build. It exists because the
 * ClickGUI is a browser you cannot script a click inside when it is running
 * inside Minecraft, and "the settings exist over the API" is not the same claim
 * as "a person can find and use them".
 */
import {defineConfig} from "vite";
import {svelte} from "@sveltejs/vite-plugin-svelte";

const CLIENT = "http://127.0.0.1:8099";

export default defineConfig({
    plugins: [svelte()],
    base: "",
    css: {preprocessorOptions: {scss: {api: "modern"}}},
    server: {
        proxy: {
            "/api": {target: CLIENT, changeOrigin: true},
            "/ws": {target: CLIENT, ws: true, changeOrigin: true},
        },
    },
});
