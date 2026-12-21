/** @type {import('tailwindcss').Config} */
module.exports = {
  content: [
    "./src/pages/**/*.{js,ts,jsx,tsx,mdx}",
    "./src/components/**/*.{js,ts,jsx,tsx,mdx}",
    "./src/app/**/*.{js,ts,jsx,tsx,mdx}",
  ],
  theme: {
    extend: {
      colors: {
        nagrik: {
          navy: "#0F2744",
          blue: "#1D4E89",
          saffron: "#D97706",
          emerald: "#047857",
          surface: "#F8FAFC",
        },
      },
    },
  },
  plugins: [],
};
