namespace Updora;

public sealed record SemVer(int Major, int Minor, int Patch, string[] Prerelease) : IComparable<SemVer>
{
    public bool IsPrerelease => Prerelease.Length > 0;

    public string Normalized => Prerelease.Length == 0
        ? $"{Major}.{Minor}.{Patch}"
        : $"{Major}.{Minor}.{Patch}-{string.Join('.', Prerelease)}";

    public static SemVer Parse(string raw)
    {
        var cleaned = raw.Trim().TrimStart('v', 'V').Split('+', 2)[0];
        var parts = cleaned.Split('-', 2);
        var core = parts[0].Split('.');
        int major = core.Length > 0 && int.TryParse(core[0], out var ma) ? ma : 0;
        int minor = core.Length > 1 && int.TryParse(core[1], out var mi) ? mi : 0;
        int patch = core.Length > 2 && int.TryParse(core[2], out var pa) ? pa : 0;
        var pre = parts.Length > 1 && parts[1].Length > 0
            ? parts[1].Split('.', StringSplitOptions.RemoveEmptyEntries)
            : Array.Empty<string>();
        return new SemVer(major, minor, patch, pre);
    }

    public static bool IsNewer(string candidate, string current) =>
        Parse(candidate).CompareTo(Parse(current)) > 0;

    public int CompareTo(SemVer? other)
    {
        if (other is null) return 1;
        if (Major != other.Major) return Major.CompareTo(other.Major);
        if (Minor != other.Minor) return Minor.CompareTo(other.Minor);
        if (Patch != other.Patch) return Patch.CompareTo(other.Patch);
        if (IsPrerelease != other.IsPrerelease) return IsPrerelease ? -1 : 1;
        for (int i = 0; i < Math.Max(Prerelease.Length, other.Prerelease.Length); i++)
        {
            if (i >= Prerelease.Length) return -1;
            if (i >= other.Prerelease.Length) return 1;
            var a = Prerelease[i];
            var b = other.Prerelease[i];
            if (a == b) continue;
            bool aNum = int.TryParse(a, out var ai);
            bool bNum = int.TryParse(b, out var bi);
            if (aNum && bNum) return ai.CompareTo(bi);
            if (aNum != bNum) return aNum ? -1 : 1;
            return string.CompareOrdinal(a, b);
        }
        return 0;
    }
}
