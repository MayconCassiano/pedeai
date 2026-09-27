/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{js,ts,tsx}"],
  theme: {
    extend: {
      colors: {
        ember: "#e8571a",
        charcoal: "#0c0a09",
        ink: "#14110f",
        ash: "#1c1917",
        coal: "#292524",
        flame: "#9b1c1f",
        cheese: "#f5c518",
        cream: "#f4efe6",
        mist: "#b8b0a4",
        gold: "#f5c518",
        wine: "#7a0d10"
      },
      fontFamily: {
        display: ['"Bebas Neue"', "Impact", "sans-serif"],
        sans: ['"DM Sans"', "system-ui", "sans-serif"]
      },
      boxShadow: {
        glow: "0 0 22px rgba(245, 197, 24, 0.28)",
        card: "0 10px 28px rgba(0, 0, 0, 0.38)"
      }
    }
  },
  plugins: []
};
