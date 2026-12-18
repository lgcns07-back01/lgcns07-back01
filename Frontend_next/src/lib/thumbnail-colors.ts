const palettes = [
  { backgroundColor: "#DDF3E4", color: "#276749" },
  { backgroundColor: "#DDEBFA", color: "#345D91" },
  { backgroundColor: "#FBE8D3", color: "#805022" },
  { backgroundColor: "#EAE0FA", color: "#7251A0" },
  { backgroundColor: "#D5F1EE", color: "#26766E" },
  { backgroundColor: "#F9E0E8", color: "#923D5C" },
  { backgroundColor: "#FFF1C7", color: "#785A16" },
  { backgroundColor: "#FADDD9", color: "#943E38" },
  { backgroundColor: "#FCE5D5", color: "#884B2C" },
  { backgroundColor: "#E4E7FA", color: "#525D99" },
  { backgroundColor: "#E7F0D2", color: "#506822" },
  { backgroundColor: "#E0EFF5", color: "#386F85" },
];

export function thumbnailColors(name: string) {
  const key = name.normalize("NFC").trim().toLowerCase().replace(/\s+/g, " ");
  // FNV-1a: deterministic unsigned 32-bit hash of the normalized name.
  let hash = 0x811c9dc5;
  for (let i = 0; i < key.length; i++) {
    hash = Math.imul(hash ^ key.charCodeAt(i), 0x01000193);
  }
  return palettes[(hash >>> 0) % palettes.length]!;
}
