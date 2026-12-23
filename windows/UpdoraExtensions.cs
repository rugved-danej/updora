using System.Reflection;
using System.Runtime.Loader;
using System.Text.Json;

namespace Updora;

public sealed record UpdoraExtensionContext(
    string CurrentVersion,
    string? ExtensionsDirectory
);

/// <summary>Unrestricted extension interface for Windows / .NET apps.</summary>
public interface IUpdoraExtension
{
    string Id { get; }
    string Name { get; }
    string Version { get; }

    void OnLoad(UpdoraExtensionContext context) { }
    void OnUnload() { }
    ReleaseAsset? OnUpdateFound(UpdoraExtensionContext context, ReleaseAsset release) => release;
    void OnInstallCompleted(UpdoraExtensionContext context, ReleaseAsset? release) { }
    string OverrideTitle(string current) => current;
}

/// <summary>Discovers `.updora.json` / `.json` plugins and `.dll` assemblies in a user-selected folder.</summary>
public sealed class UpdoraExtensionHost
{
    public string? DirectoryPath { get; }
    private readonly List<IUpdoraExtension> _runtime = [];
    private readonly List<IUpdoraExtension> _disk = [];

    public UpdoraExtensionHost(string? directoryPath = null, IEnumerable<IUpdoraExtension>? initial = null)
    {
        DirectoryPath = directoryPath;
        if (initial is not null) _runtime.AddRange(initial);
    }

    public IReadOnlyList<IUpdoraExtension> Extensions =>
        _runtime.Concat(_disk).GroupBy(e => e.Id).Select(g => g.First()).ToList();

    public void Register(IUpdoraExtension ext, UpdoraExtensionContext? ctx = null)
    {
        _runtime.RemoveAll(e => e.Id == ext.Id);
        _runtime.Add(ext);
        if (ctx is not null) ext.OnLoad(ctx);
    }

    public void Reload(UpdoraExtensionContext ctx)
    {
        foreach (var old in _disk) old.OnUnload();
        _disk.Clear();

        if (!string.IsNullOrWhiteSpace(DirectoryPath))
        {
            Directory.CreateDirectory(DirectoryPath);
            foreach (var file in Directory.GetFiles(DirectoryPath).OrderBy(f => f))
            {
                var low = file.ToLowerInvariant();
                if (low.EndsWith(".updora.json") || low.EndsWith(".json"))
                {
                    var ext = ParseJsonExtension(file);
                    if (ext is not null) _disk.Add(ext);
                }
                else if (low.EndsWith(".dll"))
                {
                    LoadAssemblyExtensions(file);
                }
            }
        }

        foreach (var ext in Extensions) ext.OnLoad(ctx);
    }

    private void LoadAssemblyExtensions(string dllPath)
    {
        try
        {
            var alc = new AssemblyLoadContext($"UpdoraExt-{Path.GetFileNameWithoutExtension(dllPath)}", isCollectible: true);
            var asm = alc.LoadFromAssemblyPath(dllPath);
            foreach (var t in asm.GetTypes())
            {
                if (!t.IsAbstract && typeof(IUpdoraExtension).IsAssignableFrom(t) &&
                    t.GetConstructor(Type.EmptyTypes) is not null)
                {
                    if (Activator.CreateInstance(t) is IUpdoraExtension ext)
                    {
                        _disk.Add(ext);
                    }
                }
            }
        }
        catch
        {
            // Ignore incompatible assemblies
        }
    }

    private static IUpdoraExtension? ParseJsonExtension(string path)
    {
        try
        {
            using var doc = JsonDocument.Parse(File.ReadAllText(path));
            var root = doc.RootElement;
            var id = root.TryGetProperty("id", out var idEl) ? idEl.GetString() : null;
            id = string.IsNullOrWhiteSpace(id) ? Path.GetFileNameWithoutExtension(path) : id;
            var name = root.TryGetProperty("name", out var nEl) ? nEl.GetString() ?? id : id;
            var ver = root.TryGetProperty("version", out var vEl) ? vEl.GetString() ?? "1.0.0" : "1.0.0";
            string? titleOverride = null;
            if (root.TryGetProperty("strings", out var st) && st.TryGetProperty("updateAvailableTitle", out var tEl))
            {
                titleOverride = tEl.GetString();
            }
            return new JsonDeclaredExtension(id, name, ver, titleOverride);
        }
        catch
        {
            return null;
        }
    }

    private sealed class JsonDeclaredExtension(string id, string name, string version, string? titleOverride) : IUpdoraExtension
    {
        public string Id { get; } = id;
        public string Name { get; } = name;
        public string Version { get; } = version;
        public string OverrideTitle(string current) => string.IsNullOrWhiteSpace(titleOverride) ? current : titleOverride;
    }
}
