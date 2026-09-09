import {REST_BASE} from "./host";
import type {
    Account,
    Alignment,
    Browser,
    ClientInfo,
    ClientUpdate,
    ClientUser,
    ConfigurableSetting,
    FileSelectDialog,
    FileSelectResult,
    GameWindow,
    GeneratorResult,
    HitResult,
    HudComponent,
    HudComponentCatalogEntry,
    Metadata,
    MinecraftKeybind,
    Module,
    PackAccount,
    PackApplyResult,
    PackInstallResult,
    PackLibrary,
    PersistentStorageItem,
    Social,
    DirectMessage,
    UploadedImage,
    Profile,
    ProfileLibrary,
    PlayerData,
    PrintableKey,
    Protocol,
    RegistryItem,
    Server,
    Session,
    Theme,
    VirtualScreen,
    World
} from "./types";
import type {PlayerInventory} from "./events";
import {isLoggingIn} from "../routes/menu/altmanager/altmanager_store";
import {replace} from "svelte-spa-router";

const API_BASE = `${REST_BASE}/api/v1`;

export async function getMetadata(): Promise<Metadata> {
    const response = await fetch(`metadata.json`);
    const data: Metadata = await response.json();

    return data;
}

export async function getModules(): Promise<Module[]> {
    const response = await fetch(`${API_BASE}/client/modules`);
    const data: [Module] = await response.json();

    return data;
}

export async function getModule(name: string): Promise<Module> {
    const response = await fetch(`${API_BASE}/client/module/${name}`);
    const data = await response.json();

    return data;
}

export async function getModuleSettings(name: string): Promise<ConfigurableSetting> {
    const searchParams = new URLSearchParams({name});

    const response = await fetch(`${API_BASE}/client/modules/settings?${searchParams.toString()}`);
    const data = await response.json();

    return data;
}

export async function setModuleSettings(name: string, settings: ConfigurableSetting) {
    const searchParams = new URLSearchParams({name});

    await fetch(`${API_BASE}/client/modules/settings?${searchParams.toString()}`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify(settings)
    });
}

export async function getSpooferSettings(): Promise<ConfigurableSetting> {
    const response = await fetch(`${API_BASE}/client/spoofer`);
    const data = await response.json();

    return data;
}

export async function setSpooferSettings(settings: ConfigurableSetting) {
    await fetch(`${API_BASE}/client/spoofer`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify(settings)
    });
}

export async function getGlobalSettings(): Promise<ConfigurableSetting> {
    const response = await fetch(`${API_BASE}/client/global`);
    const data = await response.json();

    return data;
}

export async function setGlobalSettings(settings: ConfigurableSetting) {
    await fetch(`${API_BASE}/client/global`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify(settings)
    });
}

export async function setModuleEnabled(name: string, enabled: boolean) {
    await fetch(`${API_BASE}/client/modules/toggle`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({
            name,
            enabled
        })
    });
}

/*
 * The pack browser.
 *
 * Everything goes through the client rather than straight at the service: the
 * session token lives in the client, and the digest check that makes an install
 * safe happens there too. A fetch from this page to the service directly would
 * skip both.
 *
 * The failures worth showing the player are carried in the body, not the status
 * - `getPackLibrary` answers even when the service is unreachable, so the packs
 * already on disk stay usable. Write calls do throw, with the client's own
 * message, because a failed install must not look like a successful one.
 */
async function packRequest<T>(path: string, body: unknown): Promise<T> {
    const response = await fetch(`${API_BASE}/client/packs${path}`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify(body)
    });

    if (!response.ok) {
        const reason = await response.json().catch(() => null);
        throw new Error(reason?.reason ?? `request failed (${response.status})`);
    }

    return response.status === 204 ? (undefined as T) : await response.json();
}

export async function getPackLibrary(): Promise<PackLibrary> {
    const response = await fetch(`${API_BASE}/client/packs`);

    return await response.json();
}

export async function packLogin(): Promise<PackAccount> {
    return await packRequest<PackAccount>("/login", {});
}

export async function packLogout(): Promise<void> {
    return await packRequest<void>("/logout", {});
}

export async function installPack(slug: string, version: string): Promise<PackInstallResult> {
    return await packRequest<PackInstallResult>("/install", {slug, version});
}

export async function uninstallPack(file: string): Promise<void> {
    return await packRequest<void>("/uninstall", {file});
}

export async function setPackApplied(file: string, applied: boolean): Promise<PackApplyResult> {
    return await packRequest<PackApplyResult>("/apply", {file, applied});
}

/*
 * Profiles.
 *
 * Same shape as the pack calls above and for the same reason: the read
 * answers whatever the folder holds, including files it could not parse, so
 * a broken profile is visible rather than missing. The writes throw with the
 * client's own message, because a save that did not happen must not look
 * like one that did.
 */
async function profileRequest<T>(path: string, body: unknown): Promise<T> {
    const response = await fetch(`${API_BASE}/client/profiles${path}`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify(body)
    });

    if (!response.ok) {
        const reason = await response.json().catch(() => null);
        throw new Error(reason?.reason ?? `request failed (${response.status})`);
    }

    return response.status === 204 ? (undefined as T) : await response.json();
}

/*
 * The Social screen. Reads answer whatever the local friends list holds; writes
 * throw with the client's own message, because "already a friend" and "not a
 * friend" are the two things a user can actually hit.
 */
async function socialRequest<T>(path: string, body: unknown): Promise<T> {
    const response = await fetch(`${API_BASE}/client/social${path}`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify(body)
    });

    if (!response.ok) {
        const reason = await response.json().catch(() => null);
        throw new Error(reason?.reason ?? `request failed (${response.status})`);
    }

    return response.status === 204 ? (undefined as T) : await response.json();
}

export async function getSocial(): Promise<Social> {
    const response = await fetch(`${API_BASE}/client/social`);

    return await response.json();
}

/** Just the counter, for polling. Cheap on purpose - see SocialLive. */
export async function getSocialRevision(): Promise<{ revision: number; live: boolean }> {
    const response = await fetch(`${API_BASE}/client/social/revision`);

    return await response.json();
}

export async function socialSignIn(): Promise<{ uuid: string; username: string }> {
    return await socialRequest("/signin", {});
}

// ---- Tsunami friends ------------------------------------------------------

export async function requestTsunamiFriend(name: string): Promise<void> {
    return await socialRequest<void>("/request", {name});
}

export async function acceptTsunamiFriend(uuid: string): Promise<void> {
    return await socialRequest<void>("/accept", {uuid});
}

/** Declines, cancels or unfriends - the service treats all three as one row. */
export async function removeTsunamiFriend(uuid: string): Promise<void> {
    return await socialRequest<void>("/remove", {uuid});
}

export async function blockTsunamiUser(uuid: string): Promise<void> {
    return await socialRequest<void>("/block", {uuid});
}

export async function unblockTsunamiUser(uuid: string): Promise<void> {
    return await socialRequest<void>("/unblock", {uuid});
}

// ---- conversations --------------------------------------------------------

export async function getMessages(uuid: string): Promise<DirectMessage[]> {
    const response = await fetch(`${API_BASE}/client/social/messages/${uuid}`);

    if (!response.ok) {
        const reason = await response.json().catch(() => null);
        throw new Error(reason?.reason ?? `could not read that conversation (${response.status})`);
    }

    return (await response.json()).messages;
}

export async function sendMessage(uuid: string, body: string): Promise<DirectMessage> {
    return await socialRequest<DirectMessage>(`/messages/${uuid}`, {body});
}

export async function sendImageMessage(uuid: string, attachmentId: string, caption: string | null): Promise<DirectMessage> {
    return await socialRequest<DirectMessage>(`/messages/${uuid}/image`, {attachmentId, caption});
}

export async function sharePack(uuid: string, slug: string, version: string): Promise<DirectMessage> {
    return await socialRequest<DirectMessage>(`/messages/${uuid}/pack`, {slug, version});
}

/**
 * Uploads the raw bytes of a picked file.
 *
 * Not JSON and not multipart: the page has the File already, and the service
 * decides what it is from the bytes, so there is nothing to describe.
 */
export async function uploadImage(file: File): Promise<UploadedImage> {
    const response = await fetch(`${API_BASE}/client/social/upload`, {
        method: "POST",
        body: await file.arrayBuffer()
    });

    if (!response.ok) {
        const reason = await response.json().catch(() => null);
        throw new Error(reason?.reason ?? `could not upload that image (${response.status})`);
    }

    return await response.json();
}

// ---- local friends --------------------------------------------------------

export async function addLocalFriend(name: string): Promise<void> {
    return await socialRequest<void>("/local/add", {name});
}

export async function removeLocalFriend(name: string): Promise<void> {
    return await socialRequest<void>("/local/remove", {name});
}

export async function getProfileLibrary(): Promise<ProfileLibrary> {
    const response = await fetch(`${API_BASE}/client/profiles`);

    return await response.json();
}

export async function saveProfile(name: string): Promise<Profile> {
    return await profileRequest<Profile>("/save", {name});
}

export async function loadProfile(name: string): Promise<Profile> {
    return await profileRequest<Profile>("/load", {name});
}

export async function deleteProfile(name: string): Promise<void> {
    return await profileRequest<void>("/delete", {name});
}

export async function openProfileFolder(): Promise<void> {
    return await profileRequest<void>("/folder", {});
}

export async function getPersistentStorageItems(): Promise<PersistentStorageItem[]> {
    const response = await fetch(`${API_BASE}/client/localStorage/all`);
    const data: PersistentStorageItem[] = (await response.json()).items;

    return data;
}

export async function setPersistentStorageItems(items: PersistentStorageItem[]) {
    await fetch(`${API_BASE}/client/localStorage/all`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({items})
    })
}

export async function getVirtualScreen(): Promise<VirtualScreen> {
    const response = await fetch(`${API_BASE}/client/virtualScreen`);
    const data: VirtualScreen = await response.json();

    return data;
}

export async function confirmVirtualScreen(name: string) {
    await fetch(`${API_BASE}/client/virtualScreen`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({name})
    });
}

export async function getPlayerData(): Promise<PlayerData> {
    const response = await fetch(`${API_BASE}/client/player`);
    const data: PlayerData = await response.json();

    return data;
}

export async function openFileDialog(body: FileSelectDialog): Promise<FileSelectResult> {
    const response = await fetch(`${API_BASE}/client/fileDialog`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify(body)
    });

    return await response.json();
}

export async function getPlayerInventory(): Promise<PlayerInventory> {
    const response = await fetch(`${API_BASE}/client/player/inventory`);
    const data: PlayerInventory = await response.json();

    return data;
}

export async function getCrosshairData(): Promise<HitResult> {
    const response = await fetch(`${API_BASE}/client/crosshair`);
    const data: HitResult = await response.json();

    return data;
}

export async function getPrintableKeyName(key: string): Promise<PrintableKey> {
    const searchParams = new URLSearchParams({key});

    const response = await fetch(`${API_BASE}/client/input?${searchParams.toString()}`);
    const data: PrintableKey = await response.json();

    return data;
}

export async function getMinecraftKeybinds(): Promise<MinecraftKeybind[]> {
    const response = await fetch(`${API_BASE}/client/keybinds`);
    const data: MinecraftKeybind[] = await response.json();

    return data;
}

export async function getRegistryItems(name: string): Promise<Record<string, RegistryItem>> {
    const response = await fetch(`${API_BASE}/client/registry/${name}`);
    const data: Record<string, RegistryItem> = await response.json();

    return data;
}

export async function getSession(): Promise<Session> {
    const response = await fetch(`${API_BASE}/client/session`);
    const data: Session = await response.json();

    return data;
}

export async function browse(target: string) {
    await fetch(`${API_BASE}/client/browse`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({target})
    });
}

export async function browsePath(path: string) {
    await fetch(`${API_BASE}/client/browsePath`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({path})
    });
}

export async function exitClient() {
    await fetch(`${API_BASE}/client/exit`, {
        method: "POST"
    });
}

export async function openScreen(name: string) {
    await fetch(`${API_BASE}/client/screen`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({name})
    });
}

export async function deleteScreen() {
    await fetch(`${API_BASE}/client/screen`, {
        method: "DELETE"
    });
}

export async function getServers(): Promise<Server[]> {
    const response = await fetch(`${API_BASE}/client/servers`);
    const data: Server[] = await response.json();

    return data;
}

export async function getLanServers(): Promise<Server[]> {
    const response = await fetch(`${API_BASE}/client/servers/lan`);

    if (!response.ok) {
        return [];
    }

    const data: Server[] = await response.json();

    return data;
}

export async function connectToServer(address: string) {
    await fetch(`${API_BASE}/client/servers/connect`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({address})
    });
}

export async function removeServer(id: number) {
    await fetch(`${API_BASE}/client/servers/remove`, {
        method: "DELETE",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({id})
    });
}

export async function addServer(name: string, address: string, resourcePackPolicy: string) {
    await fetch(`${API_BASE}/client/servers/add`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({name, address, resourcePackPolicy})
    });
}

export async function editServer(id: number, name: string, address: string, resourcePackPolicy: string) {
    await fetch(`${API_BASE}/client/servers/edit`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({id, name, address, resourcePackPolicy})
    });
}

export async function orderServers(order: number[]) {
    await fetch(`${API_BASE}/client/servers/order`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({order})
    });
}

export async function getProtocols(): Promise<Protocol[]> {
    const response = await fetch(`${API_BASE}/client/protocols`);
    const data: Protocol[] = await response.json();

    return data;
}

export async function getSelectedProtocol(): Promise<Protocol> {
    const response = await fetch(`${API_BASE}/client/protocols/protocol`);
    const data: Protocol = await response.json();

    return data;
}

export async function setSelectedProtocol(protocol: Protocol) {
    await fetch(`${API_BASE}/client/protocols/protocol`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({version: protocol.version})
    });
}

export async function restoreSession() {
    isLoggingIn.set(true);
    await fetch(`${API_BASE}/client/account/restore`, {
        method: "POST",
    }).finally(() => isLoggingIn.set(false));
}

export async function orderAccounts(order: number[]) {
    await fetch(`${API_BASE}/client/accounts/order`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({order})
    });
}


export async function addCrackedAccount(username: string, online: boolean) {
    await fetch(`${API_BASE}/client/accounts/new/cracked`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({username, online})
    });
}

export async function addSessionAccount(token: string) {
    await fetch(`${API_BASE}/client/accounts/new/session`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({token})
    });
}

export async function addAlteningAccount(token: string) {
    await fetch(`${API_BASE}/client/accounts/new/altening`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({token})
    });
}

export async function addMicrosoftAccountWebView() {
    await fetch(`${API_BASE}/client/accounts/new/microsoft/webview`, {
        method: "POST",
    });
}

export async function addMicrosoftAccountDeviceCode() {
    await fetch(`${API_BASE}/client/accounts/new/microsoft/device-code`, {
        method: "POST",
    });
}

export async function addMicrosoftAccountDeviceCodeCopyUrl() {
    await fetch(`${API_BASE}/client/accounts/new/microsoft/device-code/clipboard`, {
        method: "POST",
    });
}

export async function addMicrosoftAccountCredentials(email: string, password: string) {
    await fetch(`${API_BASE}/client/accounts/new/microsoft/credentials`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({email, password})
    });
}

export async function setAccountFavorite(id: number, favorite: boolean) {
    if (favorite) {
        await fetch(`${API_BASE}/client/account/favorite`, {
            method: "PUT",
            headers: {
                "Content-Type": "application/json"
            },
            body: JSON.stringify({id})
        });
    } else {
        await fetch(`${API_BASE}/client/account/favorite`, {
            method: "DELETE",
            headers: {
                "Content-Type": "application/json"
            },
            body: JSON.stringify({id})
        });
    }
}

export async function removeAccount(id: number) {
    await fetch(`${API_BASE}/client/account`, {
        method: "DELETE",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({id})
    });
}

export async function loginToAccount(id: number) {
    isLoggingIn.set(true);
    await fetch(`${API_BASE}/client/account/login`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({id})
    }).finally(() => isLoggingIn.set(false));
}

export async function directLoginToCrackedAccount(username: string, online: boolean) {
    isLoggingIn.set(true);
    await fetch(`${API_BASE}/client/account/login/cracked`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({username, online})
    }).finally(() => isLoggingIn.set(false));
}

export async function directLoginToSessionAccount(token: string) {
    isLoggingIn.set(true);
    await fetch(`${API_BASE}/client/account/login/session`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({token})
    }).finally(() => isLoggingIn.set(false));
}

export async function getAccounts(): Promise<Account[]> {
    const response = await fetch(`${API_BASE}/client/accounts`);
    const data: Account[] = await response.json();

    return data;
}

export async function getWorlds(): Promise<World[]> {
    const response = await fetch(`${API_BASE}/client/worlds`);
    const data: World[] = await response.json();

    return data;
}

export async function openWorld(name: string) {
    const response = await fetch(`${API_BASE}/client/worlds/join`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({name})
    });
}

export async function editWorld(name: string) {
    const response = await fetch(`${API_BASE}/client/worlds/edit`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({name})
    });
}

export async function removeWorld(name: string) {
    const response = await fetch(`${API_BASE}/client/worlds/delete`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({name})
    });
}

export async function getGameWindow(): Promise<GameWindow> {
    const response = await fetch(`${API_BASE}/client/window`);
    const data: GameWindow = await response.json();

    return data;
}

export async function setHudEditorSelected(selected: boolean): Promise<void> {
    await fetch(`${API_BASE}/client/hud-editor`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({selected})
    });
}

/**
 * @param id Use the ID from [getMetadata].
 */
export async function getTheme(id: string): Promise<Theme> {
    const response = await fetch(`${API_BASE}/client/theme/${id}`);
    return await response.json();
}

/**
 * @param id Use the ID from [getMetadata].
 */
export async function getComponents(id: string): Promise<HudComponent[]> {
    const response = await fetch(`${API_BASE}/client/components/${id}`);
    return await response.json();
}

export async function getNativeComponents(): Promise<HudComponent[]> {
    const response = await fetch(`${API_BASE}/client/components/native`);
    return await response.json();
}

export async function getComponentCatalog(id: string): Promise<HudComponentCatalogEntry[]> {
    const response = await fetch(`${API_BASE}/client/components/${id}/catalog`);
    return await response.json();
}

export async function addComponent(id: string): Promise<void> {
    const response = await fetch(`${API_BASE}/client/components/${id}`, {
        method: "POST"
    });

    if (!response.ok) {
        throw new Error("Failed to add HUD component");
    }
}

export async function setComponentAlignment(id: string, alignment: Alignment): Promise<void> {
    await fetch(`${API_BASE}/client/components/${id}/alignment`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify(alignment)
    });
}

export async function bringComponentToFront(id: string): Promise<number> {
    const response = await fetch(`${API_BASE}/client/components/${id}/z-index`, {
        method: "POST"
    });

    const data: { zIndex: number } = await response.json();
    return data.zIndex;
}

export async function getComponentSettings(id: string): Promise<ConfigurableSetting> {
    const response = await fetch(`${API_BASE}/client/components/${id}/settings`);
    return await response.json();
}

export function getComponentFileUrl(id: string, cacheKey?: string): string {
    const url = `${API_BASE}/client/components/${id}/file`;
    return cacheKey === undefined ? url : `${url}?v=${encodeURIComponent(cacheKey)}`;
}

export async function setComponentSettings(id: string, settings: ConfigurableSetting): Promise<void> {
    await fetch(`${API_BASE}/client/components/${id}/settings`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify(settings)
    });
}

export async function getClientInfo(): Promise<ClientInfo> {
    const response = await fetch(`${API_BASE}/client/info`);
    const data: ClientInfo = await response.json();

    return data;
}

export async function getClientUpdate(): Promise<ClientUpdate> {
    const response = await fetch(`${API_BASE}/client/update`);
    const data: ClientUpdate = await response.json();

    return data;
}

export async function reconnectToServer() {
    await fetch(`${API_BASE}/client/reconnect`, {
        method: "POST",
    });
}

export async function toggleBackgroundShaderEnabled() {
    await fetch(`${API_BASE}/client/shader`, {
        method: "POST",
    });
}

export async function getBrowser(): Promise<Browser> {
    const response = await fetch(`${API_BASE}/client/browser`);
    const data: Browser = await response.json();

    return data;
}

export async function browserNavigate(url: string) {
    await fetch(`${API_BASE}/client/browser/navigate`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({url})
    })
}

export async function browserGoForward() {
    await fetch(`${API_BASE}/client/browser/forward`, {
        method: "POST",
    });
}

export async function browserGoBack() {
    await fetch(`${API_BASE}/client/browser/back`, {
        method: "POST",
    });
}

export async function browserReload() {
    await fetch(`${API_BASE}/client/browser/reload`, {
        method: "POST",
    });
}

export async function browserForceReload() {
    await fetch(`${API_BASE}/client/browser/forceReload`, {
        method: "POST",
    });
}

export async function browserClose() {
    await fetch(`${API_BASE}/client/browser/close`, {
        method: "POST",
    });
}

export async function randomUsername(): Promise<string> {
    let response = await fetch(`${API_BASE}/client/account/random-name`, {
        method: "POST",
    });
    let data: GeneratorResult = await response.json();

    return data.name;
}

let lastTypingState: boolean | null = null;

export async function setTyping(typing: boolean) {
    if (typing === lastTypingState) return;
    lastTypingState = typing;
    await fetch(`${API_BASE}/client/typing`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify({typing})
    });
}

export async function getClientUser(): Promise<ClientUser | null> {
    const response = await fetch(`${API_BASE}/client/user`);

    if (!response.ok) {
        if (response.status === 401) {
            return null;
        }
        throw new Error(`Failed to get client user: ${response.status} ${response.statusText}`);
    }

    const data: ClientUser = await response.json();
    return data;
}

export async function loginClientUser() {
    await fetch(`${API_BASE}/client/user/login`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        }
    });
}

export async function logoutClientUser() {
    await fetch(`${API_BASE}/client/user/logout`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        }
    });
}

export function itemTextureUrl(identifier: string) {
    return `${API_BASE}/client/resource/itemTexture?id=${identifier}`
}

export function effectTextureUrl(effectId: string) {
    return `${API_BASE}/client/resource/effectTexture?id=${effectId}`
}
