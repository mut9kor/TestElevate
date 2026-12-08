import PropertiesReader from 'properties-reader';

class TestConfig {

    private static properties: any;

    private static loadProperties(): void {

        if (!this.properties) {

            this.properties = PropertiesReader(
                'src/main/resources/test.properties'
            );
        }
    }

    static get(key: string): string {

        this.loadProperties();

        const value = this.properties.get(key);

        if (value === undefined || value === null) {
            throw new Error(
                `Property '${key}' not found in test.properties`
            );
        }

        return String(value).trim();
    }

    static getBoolean(key: string): boolean {

        return this.get(key).toLowerCase() === 'true';
    }

    static getNumber(key: string): number {

        return Number(this.get(key));
    }
}

export default TestConfig;