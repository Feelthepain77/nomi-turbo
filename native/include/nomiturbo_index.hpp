#pragma once

#include <cstdint>
#include <cstddef>
#include <string>
#include <vector>

namespace nomiturbo {

constexpr uint32_t NMTI_MAGIC = 0x49544D4EU; // "NMTI" little-endian
constexpr uint32_t NMTI_VERSION = 1;

#pragma pack(push, 1)
struct NmtiHeader {
    uint32_t magic;
    uint32_t version;
    uint32_t entry_count;
    uint32_t trigram_bucket_count;
    uint64_t string_pool_offset;
    uint64_t string_pool_size;
    uint64_t entry_table_offset;
    uint64_t bucket_table_offset;
    uint64_t postings_offset;
    uint32_t postings_count;
    uint32_t reserved;
};

struct EntryDesc {
    uint32_t offset;
    uint32_t length;
};

struct TrigramBucket {
    uint32_t key;
    uint32_t offset;
    uint32_t count;
};
#pragma pack(pop)

static_assert(sizeof(NmtiHeader) == 64, "NmtiHeader must be 64 bytes");
static_assert(sizeof(EntryDesc) == 8, "EntryDesc must be 8 bytes");
static_assert(sizeof(TrigramBucket) == 12, "TrigramBucket must be 12 bytes");

bool build_index_file(const std::string& path, const std::vector<std::string>& entries);
uint64_t hash_file_fnv1a(const std::string& path);

class MappedIndex {
public:
    MappedIndex() = default;
    ~MappedIndex();

    MappedIndex(const MappedIndex&) = delete;
    MappedIndex& operator=(const MappedIndex&) = delete;

    bool open(const std::string& path);
    void close();
    bool is_open() const { return data_ != nullptr; }

    uint32_t entry_count() const { return header_ ? header_->entry_count : 0; }
    std::vector<int32_t> query(const std::string& query_str, uint32_t max_results = 0) const;

private:
    const TrigramBucket* find_bucket(uint32_t trigram_key) const;
    bool entry_contains_all_tokens(uint32_t entry_id, const std::vector<std::string>& tokens) const;

    const uint8_t* data_ = nullptr;
    size_t file_size_ = 0;
#ifdef _WIN32
    void* file_handle_ = nullptr;
    void* map_handle_ = nullptr;
#else
    int fd_ = -1;
#endif

    const NmtiHeader* header_ = nullptr;
    const char* string_pool_ = nullptr;
    const EntryDesc* entries_ = nullptr;
    const TrigramBucket* buckets_ = nullptr;
    const uint32_t* postings_ = nullptr;
};

} // namespace nomiturbo
