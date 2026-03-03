import type { Config } from "tailwindcss";
const config: Config = {
  content: ["./app/**/*.{ts,tsx}", "./src/**/*.{ts,tsx}"],
  theme: {
    extend: { colors: { brand: "#0ea5e9" } }
  },
  plugins: []
};
export default config;