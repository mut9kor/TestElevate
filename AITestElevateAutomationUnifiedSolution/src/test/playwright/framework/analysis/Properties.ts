import fs from 'fs';
import path from 'path';

/**
 * Minimal reader for src/main/resources/test.properties so the Playwright
 * pipeline honours the SAME configuration keys as the Java/Selenium stack:
 *
 *   Review_Server_Port=9099
 *   Failure_Analysis_Trigger=auto|manual
 *   Self_Healing_Auto_Correct=auto|approval|off
 *   Enable_Self_Healing=true
 *
 * Environment variables always win, so CI can override without editing files.
 */
export class Properties {

    private static cache: Record<string, string> | null = null;

    private static load(): Record<string, string> {
        if (this.cache) return this.cache;

        const result: Record<string, string> = {};
        const file = path.resolve(process.cwd(), 'src/main/resources/test.properties');

        try {
            if (fs.existsSync(file)) {
                for (const rawLine of fs.readFileSync(file, 'utf-8').split(/\r?\n/)) {
                    const line = rawLine.trim();
                    if (!line || line.startsWith('#') || line.startsWith('!')) continue;

                    const idx = line.indexOf('=');
                    if (idx === -1) continue;

                    const key = line.slice(0, idx).trim();
                    // .properties escapes ':' as '\:'
                    const value = line.slice(idx + 1).trim().replace(/\\:/g, ':');
                    if (key) result[key] = value;
                }
            }
        } catch (e) {
            console.warn(`[Properties] Could not read test.properties: ${(e as Error).message}`);
        }

        this.cache = result;
        return result;
    }

    static get(key: string, fallback = ''): string {
        const fromEnv = process.env[key];
        if (fromEnv !== undefined && fromEnv !== '') return fromEnv;

        const value = this.load()[key];
        if (value === undefined || value === '' || value === 'Key not found') return fallback;
        return value;
    }

    static getInt(key: string, fallback: number): number {
        const parsed = parseInt(this.get(key, ''), 10);
        return Number.isNaN(parsed) ? fallback : parsed;
    }

    static getBool(key: string, fallback: boolean): boolean {
        const value = this.get(key, '').toLowerCase();
        if (!value) return fallback;
        return value === 'true' || value === 'yes' || value === '1';
    }
}

